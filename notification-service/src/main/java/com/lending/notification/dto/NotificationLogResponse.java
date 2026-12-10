package com.lending.notification.dto;

import com.lending.data.entity.NotificationLogEntity;
import com.lending.data.enums.DomainEnums.Channel;

import java.time.Instant;
import java.util.UUID;

public record NotificationLogResponse(
        UUID id,
        UUID outboxEventId,
        UUID customerId,
        UUID loanId,
        Channel channel,
        String recipient,
        String renderedContent,
        String status,
        Instant sentAt
) {
    public static NotificationLogResponse from(NotificationLogEntity entity) {
        return new NotificationLogResponse(
                entity.getId(),
                entity.getOutboxEventId(),
                entity.getCustomerId(),
                entity.getLoanId(),
                entity.getChannel(),
                entity.getRecipient(),
                entity.getRenderedContent(),
                entity.getStatus(),
                entity.getSentAt()
        );
    }
}
