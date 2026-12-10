package com.lending.customer.dto;

import com.lending.data.entity.CustomerEntity;
import com.lending.data.enums.DomainEnums.Channel;

import java.time.Instant;
import java.util.UUID;

public record CustomerProfileResponse(
        UUID id,
        String fullName,
        String email,
        String phoneNumber,
        String segment,
        Integer creditScore,
        Integer consolidatedBillingDay,
        Channel preferredChannel,
        CustomerLoanLimitResponse loanLimit,
        Instant createdAt,
        Instant updatedAt
) {
    public static CustomerProfileResponse from(CustomerEntity entity) {
        return new CustomerProfileResponse(
                entity.getId(),
                entity.getFullName(),
                entity.getEmail(),
                entity.getPhoneNumber(),
                entity.getSegment(),
                entity.getCreditScore(),
                entity.getConsolidatedBillingDay(),
                entity.getPreferredChannel(),
                entity.getLoanLimit() != null ? CustomerLoanLimitResponse.from(entity.getLoanLimit()) : null,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
