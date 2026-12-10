package com.lending.customer.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record AdjustLimitRequest(
        @NotNull(message = "New max limit is required")
        @DecimalMin(value = "0.00", message = "Max limit cannot be negative")
        BigDecimal newMaxLimit
) {}
