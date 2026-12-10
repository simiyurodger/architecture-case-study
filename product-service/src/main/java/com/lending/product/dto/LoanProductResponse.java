package com.lending.product.dto;

import com.lending.data.entity.ProductEntity;
import com.lending.data.enums.DomainEnums.LoanStructure;
import com.lending.data.enums.DomainEnums.TenureUnit;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LoanProductResponse(
        UUID id,
        String code,
        String name,
        String description,
        String currency,
        BigDecimal minAmount,
        BigDecimal maxAmount,
        Integer tenureValue,
        TenureUnit tenureUnit,
        LoanStructure defaultStructure,
        Integer installmentCount,
        Integer gracePeriodDays,
        Integer writeOffDays,
        boolean active,
        List<ProductFeeResponse> fees,
        Instant createdAt,
        Instant updatedAt
) {
    public static LoanProductResponse from(ProductEntity entity) {
        List<ProductFeeResponse> feeResponses = entity.getFees() == null
                ? List.of()
                : entity.getFees().stream().map(ProductFeeResponse::from).toList();

        return new LoanProductResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getDescription(),
                entity.getCurrency(),
                entity.getMinAmount(),
                entity.getMaxAmount(),
                entity.getTenureValue(),
                entity.getTenureUnit(),
                entity.getDefaultStructure(),
                entity.getInstallmentCount(),
                entity.getGracePeriodDays(),
                entity.getWriteOffDays(),
                Boolean.TRUE.equals(entity.getActive()),
                feeResponses,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
