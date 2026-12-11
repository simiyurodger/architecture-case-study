package com.lending.notification.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lending.common.messaging.RabbitTopologyConstants;
import com.lending.notification.service.NotificationDispatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class LendingEventsNotificationConsumer {

    private final ObjectMapper objectMapper;
    private final NotificationDispatchService dispatchService;

    @RabbitListener(queues = RabbitTopologyConstants.QUEUE_NOTIFICATION_DISPATCH)
    public void onLendingEvent(Message message) throws Exception {
        String rawJson = new String(message.getBody());
        JsonNode root = objectMapper.readTree(rawJson);

        UUID eventId = UUID.fromString(root.path("eventId").asText());
        String eventType = root.path("eventType").asText();
        JsonNode payload = root.path("payload");

        UUID customerId = UUID.fromString(payload.path("customerId").asText());
        UUID loanId = payload.hasNonNull("loanId")
                ? UUID.fromString(payload.path("loanId").asText())
                : null;

        Map<String, String> variables = extractVariables(eventType, payload);
        dispatchService.dispatch(eventId, eventType, customerId, loanId, variables);
    }

    private Map<String, String> extractVariables(String eventType, JsonNode payload) {
        Map<String, String> vars = new HashMap<>();
        putIfPresent(vars, "loanReference", payload, "loanReference");
        putIfPresent(vars, "currency", payload, "currency");

        if (RabbitTopologyConstants.RK_LOAN_DISBURSED.equals(eventType)) {
            putIfPresent(vars, "amount", payload, "principalAmount");
            putIfPresent(vars, "principalAmount", payload, "principalAmount");
            putIfPresent(vars, "totalRepayable", payload, "totalRepayable");
            putIfPresent(vars, "dueDate", payload, "firstDueDate");
        } else if (RabbitTopologyConstants.RK_LOAN_REPAID.equals(eventType)) {
            putIfPresent(vars, "amount", payload, "amountPaid");
            putIfPresent(vars, "amountPaid", payload, "amountPaid");
            putIfPresent(vars, "remainingBalance", payload, "remainingBalance");
        } else if (RabbitTopologyConstants.RK_INSTALLMENT_OVERDUE.equals(eventType)) {
            putIfPresent(vars, "amount", payload, "overdueAmount");
            putIfPresent(vars, "overdueAmount", payload, "overdueAmount");
            putIfPresent(vars, "dueDate", payload, "dueDate");
            putIfPresent(vars, "installmentNumber", payload, "installmentNumber");
        } else if (RabbitTopologyConstants.RK_LOAN_DUE_REMINDER.equals(eventType)) {
            putIfPresent(vars, "amount", payload, "amountDue");
            putIfPresent(vars, "amountDue", payload, "amountDue");
            putIfPresent(vars, "dueDate", payload, "dueDate");
            putIfPresent(vars, "installmentNumber", payload, "installmentNumber");
        }
        return vars;
    }

    private void putIfPresent(Map<String, String> target, String key, JsonNode node, String field) {
        if (node.hasNonNull(field)) {
            target.put(key, node.get(field).asText());
        }
    }
}
