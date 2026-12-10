package com.lending.customer.dto;

import com.lending.data.enums.DomainEnums.Channel;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreateCustomerRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 150)
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Must be a valid email address")
        @Size(max = 150)
        String email,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^\\+[1-9]\\d{7,14}$", message = "Phone number must be in E.164 format (e.g. +254712345678)")
        String phoneNumber,

        @Size(max = 50)
        String segment,

        @Min(300) @Max(900)
        Integer creditScore,

        @Min(1) @Max(28)
        Integer consolidatedBillingDay,

        Channel preferredChannel,

        @NotNull(message = "Initial max loan limit is required")
        @DecimalMin(value = "0.00", message = "Max limit cannot be negative")
        BigDecimal initialMaxLimit,

        @Size(min = 3, max = 3)
        String currency
) {}
