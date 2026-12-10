package com.lending.product.dto;

import com.lending.data.entity.ProductFeeEntity;
import com.lending.data.enums.DomainEnums.CalculationType;
import com.lending.data.enums.DomainEnums.FeeTiming;
import com.lending.data.enums.DomainEnums.FeeType;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductFeeResponse(
        UUID id,
        FeeType feeType,
        CalculationType calculationType,
        BigDecimal amount,
        FeeTiming applicationTiming,
        Integer daysAfterDue
) {
    public static ProductFeeResponse from(ProductFeeEntity entity) {
        return new ProductFeeResponse(
                entity.getId(),
                entity.getFeeType(),
                entity.getCalculationType(),
                entity.getAmount(),
                entity.getApplicationTiming(),
                entity.getDaysAfterDue()
        );
    }
}
