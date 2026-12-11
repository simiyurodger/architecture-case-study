package com.lending.common.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.lending.common.messaging.EventPayloads.LoanDisbursedEvent;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DomainEventEnvelopeTest {

    @Test
    void serializesAndDeserializesLoanEventEnvelope() throws Exception {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        LoanDisbursedEvent payload = new LoanDisbursedEvent(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "LN-001",
                new BigDecimal("40000.0000"),
                new BigDecimal("42000.0000"),
                "KES",
                LocalDate.of(2026, 1, 31)
        );
        DomainEventEnvelope<LoanDisbursedEvent> envelope = DomainEventEnvelope.of(
                UUID.randomUUID(),
                RabbitTopologyConstants.RK_LOAN_DISBURSED,
                "LOAN",
                payload.loanId(),
                "trace-1",
                payload
        );

        String json = mapper.writeValueAsString(envelope);
        DomainEventEnvelope<?> decoded = mapper.readValue(json, DomainEventEnvelope.class);

        assertThat(decoded.eventId()).isEqualTo(envelope.eventId());
        assertThat(decoded.eventType()).isEqualTo(RabbitTopologyConstants.RK_LOAN_DISBURSED);
        assertThat(decoded.aggregateId()).isEqualTo(payload.loanId());
        assertThat(decoded.payload()).isNotNull();
        assertThat(json).contains("\"loanReference\":\"LN-001\"");
    }

    @Test
    void createsEnvelopeWithTraceAndTimestamp() {
        UUID eventId = UUID.randomUUID();
        UUID loanId = UUID.randomUUID();

        DomainEventEnvelope<String> envelope = DomainEventEnvelope.of(
                eventId,
                RabbitTopologyConstants.RK_LOAN_REPAID,
                "LOAN",
                loanId,
                "trace-2",
                "paid"
        );

        assertThat(envelope.eventId()).isEqualTo(eventId);
        assertThat(envelope.aggregateId()).isEqualTo(loanId);
        assertThat(envelope.traceId()).isEqualTo("trace-2");
        assertThat(envelope.occurredAt()).isNotNull();
    }
}
