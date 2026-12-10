package com.lending.common.outbox;

import com.lending.data.entity.OutboxEventEntity;
import com.lending.data.enums.DomainEnums.OutboxStatus;
import com.lending.data.repository.command.OutboxEventCommandRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Slf4j
@RequiredArgsConstructor
public abstract class AbstractOutboxRelay {

    private static final int MAX_RETRIES = 5;

    private final OutboxEventCommandRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;

    protected abstract String exchangeName();

    protected int batchSize() {
        return 50;
    }

    @Transactional
    public void relayPendingEvents() {
        List<OutboxEventEntity> batch = outboxRepository.claimPendingBatch(batchSize());
        if (batch.isEmpty()) {
            return;
        }

        for (OutboxEventEntity event : batch) {
            try {
                rabbitTemplate.convertAndSend(
                        exchangeName(),
                        event.getEventType(),
                        event.getPayload(),
                        message -> {
                            message.getMessageProperties().setMessageId(event.getId().toString());
                            message.getMessageProperties().setContentType("application/json");
                            message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                            return message;
                        }
                );

                outboxRepository.markPublished(event.getId(), Instant.now());
                log.debug("Published outbox event id={} type={}", event.getId(), event.getEventType());
            } catch (Exception ex) {
                int attempts = event.getRetryCount() + 1;
                OutboxStatus nextStatus = attempts >= MAX_RETRIES ? OutboxStatus.FAILED : OutboxStatus.PENDING;
                outboxRepository.recordFailure(
                        event.getId(),
                        nextStatus.name(),
                        attempts
                );

                if (nextStatus == OutboxStatus.FAILED) {
                    log.error("Outbox event id={} permanently failed after {} retries", event.getId(), attempts, ex);
                } else {
                    log.warn("Outbox event id={} publish failed (attempt {}/{}), reverted to PENDING", event.getId(), attempts, MAX_RETRIES, ex);
                }
            }
        }
    }
}
