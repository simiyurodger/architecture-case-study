package com.lending.data.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customer_loan_limits")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CustomerLoanLimitEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false, unique = true)
    private CustomerEntity customer;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "KES";

    @Column(name = "max_limit", nullable = false, precision = 19, scale = 4)
    private BigDecimal maxLimit;

    @Column(name = "utilized_limit", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal utilizedLimit = BigDecimal.ZERO;

    @Column(name = "risk_grade", nullable = false, length = 10)
    @Builder.Default
    private String riskGrade = "B";

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @Transient
    public BigDecimal getAvailableLimit() {
        return maxLimit.subtract(utilizedLimit);
    }
}
