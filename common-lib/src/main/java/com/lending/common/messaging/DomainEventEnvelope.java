package com.lending.common.messaging;

import java.time.Instant;
import java.util.UUID;

public record DomainEventEnvelope<T>(
        UUID eventId,
        String eventType,
        String aggregateType,
        UUID aggregateId,
        Instant occurredAt,
        String traceId,
        T payload
) {
    public static <T> DomainEventEnvelope<T> of(
            UUID eventId,
            String eventType,
            String aggregateType,
            UUID aggregateId,
            String traceId,
            T payload
    ) {
        return new DomainEventEnvelope<>(
                eventId,
                eventType,
                aggregateType,
                aggregateId,
                Instant.now(),
                traceId,
                payload
        );
    }
}
