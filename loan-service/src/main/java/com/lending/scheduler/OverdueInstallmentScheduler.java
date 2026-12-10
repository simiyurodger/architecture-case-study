package com.lending.loan.scheduler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lending.common.messaging.DomainEventEnvelope;
import com.lending.common.messaging.EventPayloads.InstallmentOverdueEvent;
import com.lending.common.messaging.RabbitTopologyConstants;
import com.lending.data.entity.InstallmentEntity;
import com.lending.data.entity.LoanEntity;
import com.lending.data.entity.OutboxEventEntity;
import com.lending.data.enums.DomainEnums.InstallmentStatus;
import com.lending.data.enums.DomainEnums.LoanStatus;
import com.lending.data.enums.DomainEnums.OutboxStatus;
import com.lending.data.repository.command.LoanCommandRepository;
import com.lending.data.repository.command.OutboxEventCommandRepository;
import com.lending.data.repository.query.LoanQueryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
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

    @Scheduled(cron = "${overdue.sweep-cron:0 */15 * * * *}")
    @Transactional
    public void sweepPastDueInstallments() {
        LocalDate today = LocalDate.now();
        List<InstallmentEntity> pastDue = loanQueryRepository.findPastDueInstallments(today);

        for (InstallmentEntity inst : pastDue) {
            if (inst.getStatus() == InstallmentStatus.OVERDUE) {
                continue;
            }

            inst.setStatus(InstallmentStatus.OVERDUE);
            inst.setUpdatedAt(Instant.now());

            LoanEntity loan = inst.getLoan();
            if (loan.getStatus() == LoanStatus.OPEN) {
                loan.setStatus(LoanStatus.OVERDUE);
                loan.setUpdatedAt(Instant.now());
            }
            loanCommandRepository.save(loan);

            try {
                UUID eventId = UUID.randomUUID();
                InstallmentOverdueEvent payload = new InstallmentOverdueEvent(
                        loan.getId(),
                        inst.getId(),
                        loan.getCustomerId(),
                        loan.getLoanReference(),
                        inst.getInstallmentNumber(),
                        inst.getRemainingDue(),
                        inst.getDueDate()
                );
                DomainEventEnvelope<InstallmentOverdueEvent> envelope = DomainEventEnvelope.of(
                        eventId,
                        RabbitTopologyConstants.RK_INSTALLMENT_OVERDUE,
                        "LOAN",
                        loan.getId(),
                        null,
                        payload
                );

                outboxRepository.save(OutboxEventEntity.builder()
                        .aggregateType("LOAN")
                        .aggregateId(loan.getId())
                        .eventType(RabbitTopologyConstants.RK_INSTALLMENT_OVERDUE)
                        .payload(objectMapper.writeValueAsString(envelope))
                        .status(OutboxStatus.PENDING)
                        .build());
            } catch (Exception ex) {
                log.error("Failed to enqueue overdue event for installmentId={}", inst.getId(), ex);
            }
        }
    }
}
