package com.lending.loan.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record OriginateLoanRequest(
        @NotNull(message = "customerId is required")
        UUID customerId,

        @NotNull(message = "productId is required")
        UUID productId,

        @NotNull(message = "principalAmount is required")
        @DecimalMin(value = "1.00", message = "principalAmount must be positive")
        BigDecimal principalAmount,

        boolean consolidatedBilling
) {}
