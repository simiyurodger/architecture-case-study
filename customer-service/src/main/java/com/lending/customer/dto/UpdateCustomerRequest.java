package com.lending.customer.dto;

import com.lending.data.enums.DomainEnums.Channel;
import jakarta.validation.constraints.*;

public record UpdateCustomerRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 150)
        String fullName,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^\\+[1-9]\\d{7,14}$", message = "Phone number must be in E.164 format")
        String phoneNumber,

        @Size(max = 50)
        String segment,

        @Min(300) @Max(900)
        Integer creditScore,

        @Min(1) @Max(28)
        Integer consolidatedBillingDay,

        Channel preferredChannel
) {}
