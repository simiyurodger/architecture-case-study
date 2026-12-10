package com.lending.loan.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record RecordRepaymentRequest(
        @NotNull(message = "amount is required")
        @DecimalMin(value = "0.01", message = "Repayment amount must be at least 0.01")
        BigDecimal amount,

        @NotBlank(message = "paymentReference is required")
        @Size(max = 100)
        String paymentReference,

        @Size(min = 3, max = 3, message = "currency must be a 3-letter ISO code")
        String currency
) {}
