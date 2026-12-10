package com.lending.product.dto;

import com.lending.data.enums.DomainEnums.CalculationType;
import com.lending.data.enums.DomainEnums.FeeTiming;
import com.lending.data.enums.DomainEnums.FeeType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ProductFeeRequest(
        @NotNull(message = "Fee type is required")
        FeeType feeType,

        @NotNull(message = "Calculation type is required")
        CalculationType calculationType,

        @NotNull(message = "Fee amount is required")
        @DecimalMin(value = "0.00")
        BigDecimal amount,

        @NotNull(message = "Application timing is required")
        FeeTiming applicationTiming,

        @Min(0)
        Integer daysAfterDue
) {}
