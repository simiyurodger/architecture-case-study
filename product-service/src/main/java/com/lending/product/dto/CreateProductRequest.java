package com.lending.product.dto;

import com.lending.data.enums.DomainEnums.LoanStructure;
import com.lending.data.enums.DomainEnums.TenureUnit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public record CreateProductRequest(
        @NotBlank(message = "Product code is required")
        @Size(max = 50)
        String code,

        @NotBlank(message = "Product name is required")
        @Size(max = 150)
        String name,

        String description,

        @Size(min = 3, max = 3)
        String currency,

        @NotNull @DecimalMin("1.00")
        BigDecimal minAmount,

        @NotNull @DecimalMin("1.00")
        BigDecimal maxAmount,

        @NotNull @Min(1)
        Integer tenureValue,

        @NotNull(message = "Tenure unit is required")
        TenureUnit tenureUnit,

        @NotNull(message = "Default loan structure is required")
        LoanStructure defaultStructure,

        @Min(1)
        Integer installmentCount,

        @Min(0)
        Integer gracePeriodDays,

        @Min(1)
        Integer writeOffDays,

        @Valid
        List<ProductFeeRequest> fees
) {}
