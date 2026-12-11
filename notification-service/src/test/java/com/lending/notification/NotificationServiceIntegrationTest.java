package com.lending.notification;

import com.lending.notification.service.NotificationDispatchService;
import com.lending.data.repository.query.NotificationQueryRepository;
import com.lending.data.entity.NotificationLogEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.locations=classpath:db/migration",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@Testcontainers
class NotificationServiceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private NotificationDispatchService notificationDispatchService;

    @Autowired
    private NotificationQueryRepository notificationQueryRepository;

    @Test
    void dispatchesTemplateAndSkipsDuplicateEvent() {
        UUID eventId = UUID.randomUUID();
        UUID customerId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID loanId = null;

        notificationDispatchService.dispatch(
                eventId,
                "loan.due.reminder",
                customerId,
                loanId,
                Map.of(
                        "customerName", "Wanjiku",
                        "installmentNumber", "1",
                        "loanReference", "LN-TEST",
                        "amountDue", "10000.0000",
                        "dueDate", "2026-01-31"
                )
        );

        notificationDispatchService.dispatch(
                eventId,
                "loan.due.reminder",
                customerId,
                loanId,
                Map.of()
        );

        assertThat(notificationQueryRepository.existsByOutboxEventId(eventId)).isTrue();
    }

    @Test
    void usesNormalizedLoanDisbursedTemplate() {
        UUID eventId = UUID.randomUUID();
        UUID customerId = UUID.fromString("11111111-1111-1111-1111-111111111111");

        notificationDispatchService.dispatch(
                eventId,
                "loan.disbursed",
                customerId,
                null,
                Map.of(
                        "customerName", "Wanjiku",
                        "loanReference", "LN-DISBURSED",
                        "amount", "10000.0000",
                        "dueDate", "2026-01-31"
                )
        );

        NotificationLogEntity log = notificationQueryRepository.findLogsByCustomerId(customerId)
                .stream()
                .filter(entry -> eventId.equals(entry.getOutboxEventId()))
                .findFirst()
                .orElseThrow();

        assertThat(log.getRenderedContent()).contains("LN-DISBURSED");
        assertThat(log.getRenderedContent()).doesNotContain("update for event");
    }
}
