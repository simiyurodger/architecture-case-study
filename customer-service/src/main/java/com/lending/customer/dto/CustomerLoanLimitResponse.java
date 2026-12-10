package com.lending.customer.dto;

import com.lending.data.entity.CustomerLoanLimitEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CustomerLoanLimitResponse(
        UUID limitId,
        BigDecimal maxLimit,
        BigDecimal utilizedLimit,
        BigDecimal availableLimit,
        String currency,
        Instant updatedAt
) {
    public static CustomerLoanLimitResponse from(CustomerLoanLimitEntity entity) {
        BigDecimal available = entity.getMaxLimit().subtract(entity.getUtilizedLimit());
        return new CustomerLoanLimitResponse(
                entity.getId(),
                entity.getMaxLimit(),
                entity.getUtilizedLimit(),
                available.max(BigDecimal.ZERO),
                entity.getCurrency(),
                entity.getUpdatedAt()
        );
    }
}
