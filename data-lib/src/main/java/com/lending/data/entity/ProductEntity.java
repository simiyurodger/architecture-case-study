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
@Table(name = "products")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ProductEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "KES";

    @Column(name = "min_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal minAmount;

    @Column(name = "max_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal maxAmount;

    @Column(name = "tenure_value", nullable = false)
    private Integer tenureValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "tenure_unit", nullable = false, length = 20)
    private TenureUnit tenureUnit;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_structure", nullable = false, length = 20)
    private LoanStructure defaultStructure;

    @Column(name = "installment_count", nullable = false)
    @Builder.Default
    private Integer installmentCount = 1;

    @Column(name = "grace_period_days", nullable = false)
    @Builder.Default
    private Integer gracePeriodDays = 0;

    @Column(name = "write_off_days", nullable = false)
    @Builder.Default
    private Integer writeOffDays = 90;

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ProductFeeEntity> fees = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}
