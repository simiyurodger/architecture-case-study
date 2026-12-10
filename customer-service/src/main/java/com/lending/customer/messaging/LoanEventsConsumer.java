package com.lending.customer.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lending.common.messaging.RabbitTopologyConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class LoanEventsConsumer {

    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitTopologyConstants.QUEUE_CUSTOMER_LIMIT_SYNC)
    public void onLoanEvent(Message message) throws Exception {
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();

        JsonNode root = objectMapper.readTree(message.getBody());
        JsonNode payload = root.path("payload");
        UUID customerId = UUID.fromString(payload.path("customerId").asText());

        if (RabbitTopologyConstants.RK_LOAN_DISBURSED.equals(routingKey)) {
            log.debug("Loan limit already reserved synchronously by loan service, customerId={}", customerId);
        } else if (RabbitTopologyConstants.RK_LOAN_REPAID.equals(routingKey)) {
            log.debug("Loan limit already released synchronously by loan service, customerId={}", customerId);
        } else {
            log.warn("Received unhandled routingKey={} on customer limit queue", routingKey);
        }
    }
}
