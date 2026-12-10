package com.lending.data.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "repayments")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class RepaymentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "loan_id", nullable = false)
    private UUID loanId;

    @Column(name = "payment_reference", nullable = false, unique = true, length = 100)
    private String paymentReference;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "KES";

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "allocated_to_fees", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal allocatedToFees = BigDecimal.ZERO;

    @Column(name = "allocated_to_principal", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal allocatedToPrincipal = BigDecimal.ZERO;

    @Column(name = "paid_at", nullable = false)
    @Builder.Default
    private Instant paidAt = Instant.now();
}
