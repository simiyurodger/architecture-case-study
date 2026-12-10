package com.lending.customer.messaging;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lending.common.messaging.DomainEventEnvelope;
import com.lending.common.messaging.EventPayloads.LoanDisbursedEvent;
import com.lending.common.messaging.EventPayloads.LoanRepaidEvent;
import com.lending.common.messaging.RabbitTopologyConstants;
import com.lending.customer.service.CustomerCommandService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class LoanEventsConsumer {

    private final ObjectMapper objectMapper;
    private final CustomerCommandService commandService;
    private final JdbcTemplate jdbcTemplate;

    @RabbitListener(queues = RabbitTopologyConstants.QUEUE_CUSTOMER_LIMIT_SYNC)
    @Transactional
    public void onLoanEvent(Message message) throws Exception {
        String messageId = message.getMessageProperties().getMessageId();
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();
        String body = new String(message.getBody());

        if (messageId != null && isAlreadyProcessed("customer-limit-sync:" + messageId)) {
            log.info("Skipping duplicate event messageId={} routingKey={}", messageId, routingKey);
            return;
        }

        if (RabbitTopologyConstants.RK_LOAN_DISBURSED.equals(routingKey)) {
            DomainEventEnvelope<LoanDisbursedEvent> envelope = objectMapper.readValue(
                    body, new TypeReference<>() {}
            );
            commandService.recordLimitUtilization(
                    envelope.payload().customerId(),
                    envelope.payload().principalAmount()
            );
        } else if (RabbitTopologyConstants.RK_LOAN_REPAID.equals(routingKey)) {
            DomainEventEnvelope<LoanRepaidEvent> envelope = objectMapper.readValue(
                    body, new TypeReference<>() {}
            );
            commandService.releaseLimitUtilization(
                    envelope.payload().customerId(),
                    envelope.payload().amountPaid()
            );
        } else {
            log.warn("Received unhandled routingKey={} on customer limit queue", routingKey);
        }
    }

    private boolean isAlreadyProcessed(String idempotencyKey) {
        int inserted = jdbcTemplate.update("""
                INSERT INTO idempotency_keys (idempotency_key, scope, response_status, created_at)
                VALUES (?, 'CUSTOMER_EVENT_CONSUMER', 200, NOW())
                ON CONFLICT (idempotency_key) DO NOTHING
                """, idempotencyKey);
        return inserted == 0;
    }
}
