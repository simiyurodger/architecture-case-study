package com.lending.loan.scheduler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lending.common.messaging.DomainEventEnvelope;
import com.lending.common.messaging.EventPayloads.InstallmentOverdueEvent;
import com.lending.common.messaging.EventPayloads.LoanDueReminderEvent;
import com.lending.common.messaging.RabbitTopologyConstants;
import com.lending.data.entity.FeeLedgerEntity;
import com.lending.data.entity.InstallmentEntity;
import com.lending.data.entity.LoanEntity;
import com.lending.data.entity.OutboxEventEntity;
import com.lending.data.entity.ProductFeeEntity;
import com.lending.data.enums.DomainEnums.InstallmentStatus;
import com.lending.data.enums.DomainEnums.LoanStatus;
import com.lending.data.enums.DomainEnums.OutboxStatus;
import com.lending.data.enums.DomainEnums.FeeTiming;
import com.lending.data.enums.DomainEnums.FeeType;
import com.lending.data.repository.command.CustomerCommandRepository;
import com.lending.data.repository.command.FeeLedgerCommandRepository;
import com.lending.data.repository.command.LoanCommandRepository;
import com.lending.data.repository.command.OutboxEventCommandRepository;
import com.lending.data.repository.query.LoanQueryRepository;
import com.lending.data.repository.query.ProductQueryRepository;
import com.lending.loan.fee.FeeCalculator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class OverdueInstallmentScheduler {

    private final LoanQueryRepository loanQueryRepository;
    private final LoanCommandRepository loanCommandRepository;
    private final OutboxEventCommandRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final ProductQueryRepository productQueryRepository;
    private final FeeLedgerCommandRepository feeLedgerRepository;
    private final CustomerCommandRepository customerCommandRepository;
    private final JdbcTemplate jdbcTemplate;

    @Scheduled(cron = "${overdue.sweep-cron:0 */15 * * * *}")
    @Transactional
    public void sweepPastDueInstallments() {
        LocalDate today = LocalDate.now();
        List<InstallmentEntity> pastDue = loanQueryRepository.findPastDueInstallments(today);

        for (InstallmentEntity inst : pastDue) {
            LoanEntity loan = inst.getLoan();
            boolean becameOverdue = inst.getStatus() != InstallmentStatus.OVERDUE;
            if (inst.getStatus() != InstallmentStatus.OVERDUE) {
                inst.setStatus(InstallmentStatus.OVERDUE);
                inst.setUpdatedAt(Instant.now());
            }
            if (loan.getStatus() == LoanStatus.OPEN) {
                loan.setStatus(LoanStatus.OVERDUE);
                loan.setUpdatedAt(Instant.now());
            }

            applyLateFees(loan, inst, today);

            if (shouldWriteOff(loan, inst, today)) {
                loan.setStatus(LoanStatus.WRITTEN_OFF);
                loan.setUpdatedAt(Instant.now());
                customerCommandRepository.releaseLimit(
                        loan.getCustomerId(),
                        unpaidPrincipal(loan)
                );
            }

            loanCommandRepository.save(loan);

            if (becameOverdue) {
                enqueueOverdueEvent(loan, inst);
            }
        }
    }

    @Scheduled(cron = "${daily-fee.cron:0 5 0 * * *}")
    @Transactional
    public void accrueDailyFees() {
        LocalDate today = LocalDate.now();

        for (InstallmentEntity inst : loanQueryRepository.findActiveInstallments()) {
            if (inst.getRemainingDue().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            if (inst.getLastFeeAccrualDate() != null
                    && !inst.getLastFeeAccrualDate().isBefore(today)) {
                continue;
            }

            LoanEntity loan = inst.getLoan();
            productQueryRepository.findActiveWithFeesById(loan.getProductId())
                    .ifPresent(product -> {
                        for (ProductFeeEntity fee : product.getFees()) {
                            if (fee.getFeeType() == FeeType.DAILY_FEE
                                    && fee.getApplicationTiming() == FeeTiming.DAILY_ACCRUAL) {
                                applyFee(loan, inst, fee, inst.getRemainingDue(),
                                        "daily-" + inst.getId() + "-" + today,
                                        today);
                            }
                        }
                    });

            inst.setLastFeeAccrualDate(today);
            inst.setUpdatedAt(Instant.now());
            loanCommandRepository.save(loan);
        }
    }

    @Scheduled(cron = "${due-reminder.cron:0 0 8 * * *}")
    @Transactional
    public void sendDueReminders() {
        LocalDate reminderDate = LocalDate.now().plusDays(3);

        for (InstallmentEntity inst : loanQueryRepository.findInstallmentsDueOn(reminderDate)) {
            LoanEntity loan = inst.getLoan();
            LoanDueReminderEvent payload = new LoanDueReminderEvent(
                    loan.getId(),
                    inst.getId(),
                    loan.getCustomerId(),
                    loan.getLoanReference(),
                    inst.getInstallmentNumber(),
                    inst.getRemainingDue(),
                    inst.getDueDate()
            );
            enqueueEvent(RabbitTopologyConstants.RK_LOAN_DUE_REMINDER, loan, payload);
        }
    }

    @Scheduled(cron = "${reconciliation.cron:0 30 1 * * *}")
    public void reconcileFinancialRecords() {
        Integer pendingOutboxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE status = 'PENDING'",
                Integer.class
        );
        if (pendingOutboxCount != null && pendingOutboxCount > 0) {
            log.warn("Reconciliation found pending outbox events count={}", pendingOutboxCount);
        }

        Integer balanceMismatchCount = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM loans l
                        WHERE l.status IN ('OPEN', 'OVERDUE')
                          AND ABS(l.outstanding_balance - (
                              SELECT COALESCE(SUM(i.principal_due + i.fee_due - i.paid_amount), 0)
                              FROM installments i
                              WHERE i.loan_id = l.id
                          )) >= 0.0001
                        """,
                Integer.class
        );
        if (balanceMismatchCount != null && balanceMismatchCount > 0) {
            log.warn("Reconciliation found loan balance mismatches count={}", balanceMismatchCount);
        }
    }

    private void applyLateFees(LoanEntity loan, InstallmentEntity inst, LocalDate today) {
        productQueryRepository.findActiveWithFeesById(loan.getProductId())
                .ifPresent(product -> {
                    for (ProductFeeEntity fee : product.getFees()) {
                        if (fee.getFeeType() != FeeType.LATE_FEE
                                || fee.getApplicationTiming() != FeeTiming.OVERDUE) {
                            continue;
                        }

                        LocalDate feeDate = inst.getDueDate().plusDays(fee.getDaysAfterDue());
                        if (!today.isBefore(feeDate)) {
                            applyFee(
                                    loan,
                                    inst,
                                    fee,
                                    inst.getRemainingDue(),
                                    "late-" + inst.getId(),
                                    today
                            );
                        }
                    }
                });
    }

    private void applyFee(
            LoanEntity loan,
            InstallmentEntity inst,
            ProductFeeEntity fee,
            BigDecimal baseAmount,
            String idempotencySuffix,
            LocalDate appliedDate
    ) {
        String key = fee.getId().toString() + "-" + idempotencySuffix;
        if (feeLedgerRepository.existsByIdempotencyKey(key)) {
            return;
        }

        BigDecimal amount = FeeCalculator.calculate(fee, baseAmount);
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        inst.setFeeDue(inst.getFeeDue().add(amount));
        inst.setUpdatedAt(Instant.now());
        loan.setTotalFeeAmount(loan.getTotalFeeAmount().add(amount));
        loan.setOutstandingBalance(loan.getOutstandingBalance().add(amount));
        loan.setUpdatedAt(Instant.now());

        feeLedgerRepository.save(FeeLedgerEntity.builder()
                .loanId(loan.getId())
                .installmentId(inst.getId())
                .feeType(fee.getFeeType())
                .amount(amount)
                .appliedDate(appliedDate)
                .idempotencyKey(key)
                .build());
    }

    private boolean shouldWriteOff(LoanEntity loan, InstallmentEntity inst, LocalDate today) {
        if (loan.getStatus() != LoanStatus.OVERDUE) {
            return false;
        }

        return productQueryRepository.findActiveWithFeesById(loan.getProductId())
                .map(product -> {
                    LocalDate writeOffDate = inst.getDueDate()
                            .plusDays(product.getWriteOffDays());
                    return !today.isBefore(writeOffDate);
                })
                .orElse(false);
    }

    private BigDecimal unpaidPrincipal(LoanEntity loan) {
        return loan.getInstallments().stream()
                .filter(inst -> inst.getStatus() != InstallmentStatus.PAID)
                .map(inst -> {
                    BigDecimal paidPrincipal = inst.getPaidAmount()
                            .subtract(inst.getFeeDue())
                            .max(BigDecimal.ZERO);
                    return inst.getPrincipalDue().subtract(paidPrincipal).max(BigDecimal.ZERO);
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void enqueueOverdueEvent(LoanEntity loan, InstallmentEntity inst) {
        InstallmentOverdueEvent payload = new InstallmentOverdueEvent(
                loan.getId(),
                inst.getId(),
                loan.getCustomerId(),
                loan.getLoanReference(),
                inst.getInstallmentNumber(),
                inst.getRemainingDue(),
                inst.getDueDate()
        );
        enqueueEvent(RabbitTopologyConstants.RK_INSTALLMENT_OVERDUE, loan, payload);
    }

    private void enqueueEvent(String eventType, LoanEntity loan, Object payload) {
        try {
            UUID eventId = UUID.randomUUID();
            DomainEventEnvelope<Object> envelope = DomainEventEnvelope.of(
                    eventId,
                    eventType,
                    "LOAN",
                    loan.getId(),
                    null,
                    payload
            );

            outboxRepository.save(OutboxEventEntity.builder()
                    .aggregateType("LOAN")
                    .aggregateId(loan.getId())
                    .eventType(eventType)
                    .payload(objectMapper.writeValueAsString(envelope))
                    .status(OutboxStatus.PENDING)
                    .build());
        } catch (Exception ex) {
            log.error("Failed to enqueue loan event type={} loanId={}",
                    eventType, loan.getId(), ex);
        }
    }
}
