package com.lending.data.entity;

import com.lending.data.enums.DomainEnums.*;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "loans")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LoanEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "loan_reference", nullable = false, unique = true, length = 50)
    private String loanReference;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "KES";

    @Column(name = "principal_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal principalAmount;

    @Column(name = "total_fee_amount", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal totalFeeAmount = BigDecimal.ZERO;

    @Column(name = "total_repaid_amount", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal totalRepaidAmount = BigDecimal.ZERO;

    @Column(name = "outstanding_balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal outstandingBalance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LoanStructure structure;

    @Column(name = "consolidated_billing", nullable = false)
    @Builder.Default
    private Boolean consolidatedBilling = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LoanStatus status;

    @Column(name = "disbursed_at", nullable = false)
    @Builder.Default
    private Instant disbursedAt = Instant.now();

    @Column(name = "closed_at")
    private Instant closedAt;

    @OneToMany(mappedBy = "loan", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("installmentNumber ASC")
    @Builder.Default
    private List<InstallmentEntity> installments = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}
