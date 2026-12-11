package com.lending.loan.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lending.common.exception.BusinessException;
import com.lending.common.exception.ResourceNotFoundException;
import com.lending.common.audit.AuditOperation;
import com.lending.common.messaging.DomainEventEnvelope;
import com.lending.common.messaging.EventPayloads.LoanDisbursedEvent;
import com.lending.common.messaging.EventPayloads.LoanRepaidEvent;
import com.lending.common.messaging.RabbitTopologyConstants;
import com.lending.data.entity.CustomerEntity;
import com.lending.data.entity.FeeLedgerEntity;
import com.lending.data.entity.InstallmentEntity;
import com.lending.data.entity.LoanEntity;
import com.lending.data.entity.OutboxEventEntity;
import com.lending.data.entity.ProductEntity;
import com.lending.data.entity.ProductFeeEntity;
import com.lending.data.entity.RepaymentEntity;
import com.lending.data.enums.DomainEnums.CalculationType;
import com.lending.data.enums.DomainEnums.FeeTiming;
import com.lending.data.enums.DomainEnums.FeeType;
import com.lending.data.enums.DomainEnums.InstallmentStatus;
import com.lending.data.enums.DomainEnums.LoanStatus;
import com.lending.data.enums.DomainEnums.LoanStructure;
import com.lending.data.enums.DomainEnums.OutboxStatus;
import com.lending.data.enums.DomainEnums.TenureUnit;
import com.lending.data.repository.command.CustomerCommandRepository;
import com.lending.data.repository.command.LoanCommandRepository;
import com.lending.data.repository.command.OutboxEventCommandRepository;
import com.lending.data.repository.query.CustomerQueryRepository;
import com.lending.data.repository.query.LoanQueryRepository;
import com.lending.data.repository.query.ProductQueryRepository;
import com.lending.loan.dto.LoanResponse;
import com.lending.loan.dto.OriginateLoanRequest;
import com.lending.loan.dto.RecordRepaymentRequest;
import io.micrometer.tracing.Tracer;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Service
@RequiredArgsConstructor
public class LoanCommandService {

    private final LoanCommandRepository loanCommandRepository;
    private final LoanQueryRepository loanQueryRepository;
    private final CustomerQueryRepository customerQueryRepository;
    private final ProductQueryRepository productQueryRepository;
    private final CustomerCommandRepository customerCommandRepository;
    private final OutboxEventCommandRepository outboxRepository;
    private final EntityManager entityManager;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final Tracer tracer;
    @Transactional
    @AuditOperation(operation = "ORIGINATE_LOAN", entityType = "LOAN")
    public LoanResponse originateLoan(OriginateLoanRequest req, String idempotencyKey) {
        boolean hasIdempotencyKey = idempotencyKey != null && !idempotencyKey.isBlank();

        if (hasIdempotencyKey) {
            
            if (idempotencyKey.trim().length() > 50) {
                throw new BusinessException(
                        org.springframework.http.HttpStatus.BAD_REQUEST,
                        "INVALID_IDEMPOTENCY_KEY",
                        "Idempotency-Key must not exceed 50 characters"
                );
            }

            var existing = loanQueryRepository.findWithInstallmentsByReference(idempotencyKey.trim());
            if (existing.isPresent()) {
                return LoanResponse.from(existing.get());
            }
        }

        CustomerEntity customer = customerQueryRepository.findWithLimitById(req.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer", req.customerId()));

        ProductEntity product = productQueryRepository.findActiveWithFeesById(req.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Active Product", req.productId()));

        validateEligibility(customer, product, req.principalAmount());

        BigDecimal originationFees = calculateOriginationFees(product, req.principalAmount());
        BigDecimal totalRepayable = req.principalAmount().add(originationFees);
        int reserved = customerCommandRepository.reserveLimit(
                customer.getId(),
                req.principalAmount()
        );
        if (reserved != 1) {
            throw BusinessException.unprocessable(
                    "INSUFFICIENT_CREDIT_LIMIT",
                    "Requested principal (" + req.principalAmount() +
                            ") exceeds customer available limit"
            );
        }

        String reference = hasIdempotencyKey ? idempotencyKey.trim() : generateLoanReference();

        LoanEntity loan = LoanEntity.builder()
                .loanReference(reference)
                .customerId(customer.getId())
                .productId(product.getId())
                .currency(product.getCurrency())
                .principalAmount(req.principalAmount())
                .totalFeeAmount(originationFees)
                .totalRepaidAmount(BigDecimal.ZERO)
                .outstandingBalance(totalRepayable)
                .structure(product.getDefaultStructure())
                .consolidatedBilling(req.consolidatedBilling())
                .status(LoanStatus.OPEN)
                .disbursedAt(Instant.now())
                .build();

        List<InstallmentEntity> schedule = buildSchedule(loan, customer, product, originationFees);
        loan.setInstallments(schedule);

        LoanEntity savedLoan = loanCommandRepository.save(loan);
        if (originationFees.compareTo(BigDecimal.ZERO) > 0) {
            FeeLedgerEntity feeEntry = FeeLedgerEntity.builder()
                    .loanId(savedLoan.getId())
                    .feeType(FeeType.SERVICE_FEE)
                    .amount(originationFees)
                    .appliedDate(LocalDate.now())
                    .idempotencyKey("orig-fee-" + savedLoan.getId())
                    .notes("Origination service fee applied at disbursement")
                    .build();
            entityManager.persist(feeEntry);
        }

        LocalDate firstDueDate = schedule.getFirst().getDueDate();
        LoanDisbursedEvent eventPayload = new LoanDisbursedEvent(
                savedLoan.getId(),
                savedLoan.getCustomerId(),
                savedLoan.getLoanReference(),
                savedLoan.getPrincipalAmount(),
                totalRepayable,
                savedLoan.getCurrency(),
                firstDueDate
        );
        enqueueOutboxEvent(RabbitTopologyConstants.RK_LOAN_DISBURSED, savedLoan.getId(), eventPayload);

        log.info("Originated loan ref={} id={} customerId={} principal={} fees={}",
                savedLoan.getLoanReference(), savedLoan.getId(), savedLoan.getCustomerId(),
                savedLoan.getPrincipalAmount(), originationFees);

        return LoanResponse.from(savedLoan);
    }

    @Transactional
    @AuditOperation(operation = "RECORD_REPAYMENT", entityType = "LOAN")
    public LoanResponse recordRepayment(UUID loanId, RecordRepaymentRequest req) {
        LoanEntity loan = loanQueryRepository.findWithInstallmentsById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan", loanId));

        if (loan.getStatus() == LoanStatus.CLOSED
                || loan.getStatus() == LoanStatus.WRITTEN_OFF
                || loan.getStatus() == LoanStatus.CANCELLED) {
            throw BusinessException.unprocessable(
                    "LOAN_NOT_ACTIVE",
                    "Cannot accept repayment for loan in status: " + loan.getStatus()
            );
        }

        if (req.currency() != null && !req.currency().equalsIgnoreCase(loan.getCurrency())) {
            throw BusinessException.unprocessable(
                    "CURRENCY_MISMATCH",
                    "Repayment currency (" + req.currency() + ") does not match loan currency (" + loan.getCurrency() + ")"
            );
        }

        if (req.amount().compareTo(loan.getOutstandingBalance()) > 0) {
            throw BusinessException.unprocessable(
                    "OVERPAYMENT_NOT_ALLOWED",
                    "Repayment amount (" + req.amount() + ") exceeds outstanding balance (" + loan.getOutstandingBalance() + ")"
            );
        }

        BigDecimal remainingToAllocate = req.amount();
        BigDecimal totalAllocatedToFees = BigDecimal.ZERO;
        BigDecimal totalAllocatedToPrincipal = BigDecimal.ZERO;

        for (InstallmentEntity inst : loan.getInstallments()) {
            if (BigDecimal.ZERO.compareTo(remainingToAllocate) >= 0) {
                break;
            }
            if (inst.getStatus() == InstallmentStatus.PAID) {
                continue;
            }

            BigDecimal alreadyPaid = inst.getPaidAmount();
            BigDecimal unpaidFees = inst.getFeeDue().subtract(alreadyPaid).max(BigDecimal.ZERO);
            BigDecimal feePayment = remainingToAllocate.min(unpaidFees);
            remainingToAllocate = remainingToAllocate.subtract(feePayment);
            totalAllocatedToFees = totalAllocatedToFees.add(feePayment);

            BigDecimal paidTowardPrincipal = alreadyPaid.subtract(inst.getFeeDue()).max(BigDecimal.ZERO);
            BigDecimal unpaidPrincipal = inst.getPrincipalDue().subtract(paidTowardPrincipal).max(BigDecimal.ZERO);
            BigDecimal principalPayment = remainingToAllocate.min(unpaidPrincipal);
            remainingToAllocate = remainingToAllocate.subtract(principalPayment);
            totalAllocatedToPrincipal = totalAllocatedToPrincipal.add(principalPayment);

            inst.setPaidAmount(alreadyPaid.add(feePayment).add(principalPayment));
            inst.setUpdatedAt(Instant.now());

            if (BigDecimal.ZERO.compareTo(inst.getRemainingDue()) >= 0) {
                inst.setStatus(InstallmentStatus.PAID);
            } else {
                inst.setStatus(InstallmentStatus.PARTIAL);
            }
        }

        BigDecimal newRepaid = loan.getTotalRepaidAmount().add(req.amount());
        BigDecimal newOutstanding = loan.getOutstandingBalance().subtract(req.amount()).max(BigDecimal.ZERO);
        loan.setTotalRepaidAmount(newRepaid);
        loan.setOutstandingBalance(newOutstanding);
        loan.setUpdatedAt(Instant.now());

        boolean fullySettled = BigDecimal.ZERO.compareTo(newOutstanding) >= 0;
        if (fullySettled) {
            loan.setStatus(LoanStatus.CLOSED);
            loan.setClosedAt(Instant.now());
        } else if (loan.getStatus() == LoanStatus.OVERDUE && hasNoPastDueInstallments(loan)) {
            loan.setStatus(LoanStatus.OPEN);
        }

        LoanEntity savedLoan = loanCommandRepository.save(loan);

        RepaymentEntity repayment = RepaymentEntity.builder()
                .loanId(savedLoan.getId())
                .paymentReference(req.paymentReference())
                .currency(req.currency() != null ? req.currency().toUpperCase() : savedLoan.getCurrency())
                .amount(req.amount())
                .allocatedToFees(totalAllocatedToFees)
                .allocatedToPrincipal(totalAllocatedToPrincipal)
                .paidAt(Instant.now())
                .build();
        entityManager.persist(repayment);

        if (totalAllocatedToPrincipal.compareTo(BigDecimal.ZERO) > 0) {
            customerCommandRepository.releaseLimit(
                    savedLoan.getCustomerId(),
                    totalAllocatedToPrincipal
            );
        }

        LoanRepaidEvent eventPayload = new LoanRepaidEvent(
                savedLoan.getId(),
                savedLoan.getCustomerId(),
                savedLoan.getLoanReference(),
                req.amount(),
                newOutstanding,
                fullySettled
        );
        enqueueOutboxEvent(RabbitTopologyConstants.RK_LOAN_REPAID, savedLoan.getId(), eventPayload);

        log.info("Recorded repayment ref={} amount={} fees={} principal={} remaining={} settled={}",
                savedLoan.getLoanReference(), req.amount(), totalAllocatedToFees, totalAllocatedToPrincipal, newOutstanding, fullySettled);

        return LoanResponse.from(savedLoan);
    }

    @Transactional
    @AuditOperation(operation = "CANCEL_LOAN", entityType = "LOAN")
    public LoanResponse cancelLoan(UUID loanId) {
        LoanEntity loan = loanQueryRepository.findWithInstallmentsById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan", loanId));

        if (loan.getStatus() != LoanStatus.OPEN) {
            throw BusinessException.unprocessable(
                    "LOAN_NOT_CANCELLABLE",
                    "Cannot cancel loan in status: " + loan.getStatus()
            );
        }

        loan.setStatus(LoanStatus.CANCELLED);
        loan.setUpdatedAt(Instant.now());
        customerCommandRepository.releaseLimit(
                loan.getCustomerId(),
                unpaidPrincipal(loan)
        );

        return LoanResponse.from(loanCommandRepository.save(loan));
    }

    @Transactional
    @AuditOperation(operation = "WRITE_OFF_LOAN", entityType = "LOAN")
    public LoanResponse writeOffLoan(UUID loanId) {
        LoanEntity loan = loanQueryRepository.findWithInstallmentsById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan", loanId));

        if (loan.getStatus() != LoanStatus.OVERDUE) {
            throw BusinessException.unprocessable(
                    "LOAN_NOT_OVERDUE",
                    "Cannot write off loan in status: " + loan.getStatus()
            );
        }

        ProductEntity product = productQueryRepository.findActiveWithFeesById(loan.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Active Product", loan.getProductId()));

        LocalDate oldestDueDate = loan.getInstallments().stream()
                .map(InstallmentEntity::getDueDate)
                .filter(dueDate -> dueDate.isBefore(LocalDate.now()))
                .min(LocalDate::compareTo)
                .orElse(LocalDate.now());

        if (LocalDate.now().isBefore(oldestDueDate.plusDays(product.getWriteOffDays()))) {
            throw BusinessException.unprocessable(
                    "WRITE_OFF_NOT_DUE",
                    "Loan cannot be written off before " + oldestDueDate.plusDays(product.getWriteOffDays())
            );
        }

        loan.setStatus(LoanStatus.WRITTEN_OFF);
        loan.setUpdatedAt(Instant.now());
        customerCommandRepository.releaseLimit(
                loan.getCustomerId(),
                unpaidPrincipal(loan)
        );

        return LoanResponse.from(loanCommandRepository.save(loan));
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

    private void validateEligibility(CustomerEntity customer, ProductEntity product, BigDecimal principal) {
        if (product.getMinAmount().compareTo(principal) > 0 || principal.compareTo(product.getMaxAmount()) > 0) {
            throw BusinessException.unprocessable(
                    "AMOUNT_OUT_OF_PRODUCT_BOUNDS",
                    "Requested principal must be between " + product.getMinAmount() + " and " + product.getMaxAmount()
            );
        }

        BigDecimal availableLimit = customerQueryRepository.findAvailableLimitByCustomerId(customer.getId())
                .orElse(BigDecimal.ZERO);
        if (principal.compareTo(availableLimit) > 0) {
            throw BusinessException.unprocessable(
                    "INSUFFICIENT_CREDIT_LIMIT",
                    "Requested principal (" + principal + ") exceeds customer available limit (" + availableLimit + ")"
            );
        }
    }

    private BigDecimal calculateOriginationFees(ProductEntity product, BigDecimal principal) {
        if (product.getFees() == null || product.getFees().isEmpty()) {
            return BigDecimal.ZERO;
        }
        BigDecimal total = BigDecimal.ZERO;
        for (ProductFeeEntity fee : product.getFees()) {
            if (fee.getApplicationTiming() == FeeTiming.ORIGINATION) {
                if (fee.getCalculationType() == CalculationType.FIXED) {
                    total = total.add(fee.getAmount());
                } else if (fee.getCalculationType() == CalculationType.PERCENTAGE) {
                    BigDecimal pct = fee.getAmount().divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
                    total = total.add(principal.multiply(pct).setScale(4, RoundingMode.HALF_UP));
                }
            }
        }
        return total;
    }

    private List<InstallmentEntity> buildSchedule(
            LoanEntity loan,
            CustomerEntity customer,
            ProductEntity product,
            BigDecimal totalFees
    ) {
        int count = product.getDefaultStructure() == LoanStructure.LUMP_SUM
                ? 1
                : Math.max(1, product.getInstallmentCount());

        LocalDate baseDueDate = resolveFirstDueDate(customer, product, Boolean.TRUE.equals(loan.getConsolidatedBilling()));
        long stepDays = Math.max(1L, toTotalDays(product.getTenureValue(), product.getTenureUnit()) / count);

        BigDecimal principalPerInst = loan.getPrincipalAmount().divide(BigDecimal.valueOf(count), 4, RoundingMode.DOWN);
        BigDecimal feePerInst = totalFees.divide(BigDecimal.valueOf(count), 4, RoundingMode.DOWN);

        BigDecimal principalRemainder = loan.getPrincipalAmount().subtract(principalPerInst.multiply(BigDecimal.valueOf(count)));
        BigDecimal feeRemainder = totalFees.subtract(feePerInst.multiply(BigDecimal.valueOf(count)));

        List<InstallmentEntity> installments = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            BigDecimal pDue = (i == count) ? principalPerInst.add(principalRemainder) : principalPerInst;
            BigDecimal fDue = (i == count) ? feePerInst.add(feeRemainder) : feePerInst;
            LocalDate dueDate = (i == 1) ? baseDueDate : baseDueDate.plusDays(stepDays * (i - 1));

            installments.add(InstallmentEntity.builder()
                    .loan(loan)
                    .installmentNumber(i)
                    .dueDate(dueDate)
                    .principalDue(pDue)
                    .feeDue(fDue)
                    .paidAmount(BigDecimal.ZERO)
                    .status(InstallmentStatus.PENDING)
                    .build());
        }
        return installments;
    }

    private LocalDate resolveFirstDueDate(CustomerEntity customer, ProductEntity product, boolean consolidatedBilling) {
        LocalDate standardDueDate = LocalDate.now().plusDays(
                toTotalDays(product.getTenureValue(), product.getTenureUnit()) / Math.max(1, product.getInstallmentCount())
        );

        if (!consolidatedBilling) {
            return standardDueDate;
        }

        return loanQueryRepository.findNextActiveConsolidatedDueDate(customer.getId())
                .orElseGet(() -> {
                    Integer billingDay = customer.getConsolidatedBillingDay();
                    if (billingDay == null) {
                        return standardDueDate;
                    }
                    LocalDate today = LocalDate.now();
                    int safeDay = Math.min(billingDay, today.lengthOfMonth());
                    LocalDate candidate = today.withDayOfMonth(safeDay);
                    if (!candidate.isAfter(today)) {
                        LocalDate nextMonth = today.plusMonths(1);
                        candidate = nextMonth.withDayOfMonth(Math.min(billingDay, nextMonth.lengthOfMonth()));
                    }
                    return candidate;
                });
    }

    private long toTotalDays(int value, TenureUnit unit) {
        return switch (unit) {
            case DAYS -> value;
            case MONTHS -> value * 30L;
        };
    }

    private boolean hasNoPastDueInstallments(LoanEntity loan) {
        return loan.getInstallments().stream()
                .noneMatch(i -> i.getStatus() == InstallmentStatus.OVERDUE);
    }

    private String generateLoanReference() {
        String datePart = DateTimeFormatter.BASIC_ISO_DATE.format(LocalDate.now());
        int rand = ThreadLocalRandom.current().nextInt(100000, 999999);
        return "LN-" + datePart + "-" + rand;
    }

    private <T> void enqueueOutboxEvent(String eventType, UUID aggregateId, T payload) {
        try {
            String traceId = (tracer != null && tracer.currentSpan() != null)
                    ? tracer.currentSpan().context().traceId()
                    : null;

            OutboxEventEntity outbox = OutboxEventEntity.builder()
                    .aggregateType("LOAN")
                    .aggregateId(aggregateId)
                    .eventType(eventType)
                    .payload("{}")
                    .status(OutboxStatus.PENDING)
                    .build();

            entityManager.persist(outbox);
            entityManager.flush();

            DomainEventEnvelope<T> envelope = DomainEventEnvelope.of(
                    outbox.getId(),
                    eventType,
                    "LOAN",
                    aggregateId,
                    traceId,
                    payload
            );
            outbox.setPayload(objectMapper.writeValueAsString(envelope));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize outbox event payload", e);
        }
    }
}
