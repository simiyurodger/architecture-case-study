package com.lending.loan;

import com.lending.data.repository.query.CustomerQueryRepository;
import com.lending.loan.dto.LoanResponse;
import com.lending.loan.dto.OriginateLoanRequest;
import com.lending.loan.dto.RecordRepaymentRequest;
import com.lending.loan.service.LoanCommandService;
import com.lending.data.enums.DomainEnums.LoanStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.locations=classpath:db/migration",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.task.scheduling.enabled=false"
})
@Testcontainers
class LoanServiceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private LoanCommandService loanCommandService;

    @Autowired
    private CustomerQueryRepository customerQueryRepository;

    @Test
    void originatesRepaysAndReleasesCustomerLimit() {
        UUID customerId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID productId = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
        BigDecimal principal = new BigDecimal("10000.0000");

        LoanResponse loan = loanCommandService.originateLoan(
                new OriginateLoanRequest(customerId, productId, principal, false),
                "idem-test-" + UUID.randomUUID()
        );

        assertThat(loan.status()).isEqualTo(LoanStatus.OPEN);
        assertThat(loan.outstandingBalance()).isEqualByComparingTo(new BigDecimal("11500.0000"));
        assertThat(loan.installments()).hasSize(3);
        assertThat(customerQueryRepository.findWithLimitById(customerId)
                .orElseThrow()
                .getLoanLimit()
                .getUtilizedLimit())
                .isEqualByComparingTo(principal);

        LoanResponse repaid = loanCommandService.recordRepayment(
                loan.id(),
                new RecordRepaymentRequest(
                        new BigDecimal("11500.0000"),
                        "PAY-" + UUID.randomUUID(),
                        "KES"
                )
        );

        assertThat(repaid.status()).isEqualTo(LoanStatus.CLOSED);
        assertThat(repaid.outstandingBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(customerQueryRepository.findWithLimitById(customerId)
                .orElseThrow()
                .getLoanLimit()
                .getUtilizedLimit())
                .isEqualByComparingTo(BigDecimal.ZERO);
    }
}
