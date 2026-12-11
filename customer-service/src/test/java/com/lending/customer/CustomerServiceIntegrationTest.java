package com.lending.customer;

import com.lending.customer.dto.AdjustLimitRequest;
import com.lending.customer.dto.CreateCustomerRequest;
import com.lending.customer.dto.CustomerProfileResponse;
import com.lending.customer.service.CustomerCommandService;
import com.lending.data.enums.DomainEnums.Channel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.locations=classpath:db/migration",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@Testcontainers
class CustomerServiceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private CustomerCommandService customerCommandService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void createsCustomerAndAdjustsLimit() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        CreateCustomerRequest request = new CreateCustomerRequest(
                "Test Customer",
                "test-" + suffix + "@example.com",
                "+2547" + String.format("%08d", Math.abs(suffix.hashCode()) % 100000000),
                "STANDARD",
                700,
                25,
                Channel.SMS,
                new BigDecimal("100000.0000"),
                "KES"
        );

        CustomerProfileResponse created = customerCommandService.createCustomer(request);
        CustomerProfileResponse adjusted = customerCommandService.adjustMaxLimit(
                created.id(),
                new AdjustLimitRequest(new BigDecimal("125000.0000"))
        );

        assertThat(adjusted.loanLimit().maxLimit())
                .isEqualByComparingTo(new BigDecimal("125000.0000"));
        assertThat(adjusted.loanLimit().utilizedLimit())
                .isEqualByComparingTo(BigDecimal.ZERO);
        Integer auditCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE entity_type = 'CUSTOMER'",
                Integer.class
        );
        assertThat(auditCount).isGreaterThanOrEqualTo(2);
    }
}
