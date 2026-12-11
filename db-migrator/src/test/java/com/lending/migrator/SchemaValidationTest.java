package com.lending.migrator;

import com.lending.data.repository.query.CustomerQueryRepository;
import com.lending.data.repository.query.ProductQueryRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        classes = SchemaValidationTest.ValidationTestConfig.class,
        properties = {
                "spring.jpa.hibernate.ddl-auto=validate",
                "spring.flyway.locations=classpath:db/migration"
        }
)
@Testcontainers
class SchemaValidationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private Flyway flyway;
    @Autowired private CustomerQueryRepository customerQueryRepository;
    @Autowired private ProductQueryRepository productQueryRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Configuration
    @EnableAutoConfiguration
    @EntityScan(basePackages = "com.lending.data.entity")
    @EnableJpaRepositories(basePackages = "com.lending.data.repository")
    static class ValidationTestConfig {}

    @Test
    void shouldValidateAllElevenEntitiesAndSeedData() {
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("4");
        assertThat(flyway.info().pending()).isEmpty();

        var customer = customerQueryRepository.findWithLimitById(
                UUID.fromString("11111111-1111-1111-1111-111111111111"));
        assertThat(customer).isPresent();
        assertThat(customer.get().getFullName()).isEqualTo("Wanjiku Kamau");
        assertThat(customer.get().getLoanLimit().getMaxLimit())
                .isEqualByComparingTo(new BigDecimal("250000.0000"));

        var products = productQueryRepository.findAllActiveWithFees();
        assertThat(products).hasSize(2);

        Integer templateCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM notification_templates WHERE active = true", Integer.class);
        assertThat(templateCount).isGreaterThanOrEqualTo(5);

        Integer dueReminderCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM notification_templates WHERE event_type = 'loan.due.reminder'",
                Integer.class);
        assertThat(dueReminderCount).isEqualTo(2);

        Integer normalizedTemplateCount = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM notification_templates
                        WHERE event_type IN (
                            'loan.disbursed',
                            'loan.installment.overdue',
                            'loan.repaid',
                            'loan.due.reminder'
                        )
                        """,
                Integer.class);
        assertThat(normalizedTemplateCount).isGreaterThanOrEqualTo(7);
    }
}
