package com.lending.notification.service;

import com.lending.common.exception.ResourceNotFoundException;
import com.lending.data.entity.CustomerEntity;
import com.lending.data.entity.NotificationLogEntity;
import com.lending.data.entity.NotificationTemplateEntity;
import com.lending.data.enums.DomainEnums.Channel;
import com.lending.data.repository.command.NotificationLogCommandRepository;
import com.lending.data.repository.query.CustomerQueryRepository;
import com.lending.data.repository.query.NotificationQueryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDispatchService {

    private final CustomerQueryRepository customerQueryRepository;
    private final NotificationQueryRepository notificationQueryRepository;
    private final NotificationLogCommandRepository notificationLogCommandRepository;

    @Transactional
    public void dispatch(
            UUID outboxEventId,
            String eventType,
            UUID customerId,
            UUID loanId,
            Map<String, String> variables
    ) {
        if (notificationQueryRepository.existsByOutboxEventId(outboxEventId)) {
            log.info("Skipping duplicate notification for outboxEventId={}", outboxEventId);
            return;
        }

        CustomerEntity customer = customerQueryRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", customerId));

        Channel channel = customer.getPreferredChannel() != null ? customer.getPreferredChannel() : Channel.SMS;
        String segment = customer.getSegment() != null ? customer.getSegment() : "STANDARD";

        List<NotificationTemplateEntity> templates =
                notificationQueryRepository.findMatchingTemplates(eventType, channel, segment);

        String renderedBody;
        if (templates.isEmpty()) {
            log.warn("No active template found for eventType={} channel={} segment={} — using fallback message",
                    eventType, channel, segment);
            renderedBody = buildFallbackMessage(eventType, customer, variables);
        } else {
            NotificationTemplateEntity template = templates.getFirst();
            renderedBody = renderTemplate(template.getBodyTemplate(), customer, variables);
        }

        String recipient = resolveRecipient(customer, channel);

        // Simulated gateway dispatch (SMS / Email / Push provider integration point)
        log.info("DISPATCH [{}] -> recipient={} | outboxEventId={} | message=\"{}\"",
                channel, recipient, outboxEventId, renderedBody);

        NotificationLogEntity logEntry = NotificationLogEntity.builder()
                .outboxEventId(outboxEventId)
                .customerId(customer.getId())
                .loanId(loanId)
                .channel(channel)
                .recipient(recipient)
                .renderedContent(renderedBody)
                .status("SENT")
                .build();

        notificationLogCommandRepository.save(logEntry);
    }

    private String renderTemplate(String template, CustomerEntity customer, Map<String, String> variables) {
        String result = template
                .replace("{{customerName}}", customer.getFullName())
                .replace("{{fullName}}", customer.getFullName());

        for (Map.Entry<String, String> entry : variables.entrySet()) {
            String value = entry.getValue() != null ? entry.getValue() : "";
            result = result.replace("{{" + entry.getKey() + "}}", value);
        }
        return result;
    }

    private String buildFallbackMessage(String eventType, CustomerEntity customer, Map<String, String> variables) {
        return "Hello " + customer.getFullName() + ", update for event " + eventType + ": " + variables;
    }

    private String resolveRecipient(CustomerEntity customer, Channel channel) {
        return switch (channel) {
            case SMS -> customer.getPhoneNumber();
            case EMAIL -> customer.getEmail();
            case PUSH -> "push-token:" + customer.getId();
        };
    }
}
