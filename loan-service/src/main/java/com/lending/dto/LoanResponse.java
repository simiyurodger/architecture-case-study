package com.lending.loan.dto;

import com.lending.data.entity.LoanEntity;
import com.lending.data.enums.DomainEnums.LoanStatus;
import com.lending.data.enums.DomainEnums.LoanStructure;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LoanResponse(
        UUID id,
        String loanReference,
        UUID customerId,
        UUID productId,
        String currency,
        BigDecimal principalAmount,
        BigDecimal totalFeeAmount,
        BigDecimal totalRepaidAmount,
        BigDecimal outstandingBalance,
        LoanStructure structure,
        boolean consolidatedBilling,
        LoanStatus status,
        Instant disbursedAt,
        Instant closedAt,
        List<InstallmentResponse> installments
) {
    public static LoanResponse from(LoanEntity entity) {
        List<InstallmentResponse> schedule = entity.getInstallments() == null
                ? List.of()
                : entity.getInstallments().stream().map(InstallmentResponse::from).toList();

        return new LoanResponse(
                entity.getId(),
                entity.getLoanReference(),
                entity.getCustomerId(),
                entity.getProductId(),
                entity.getCurrency(),
                entity.getPrincipalAmount(),
                entity.getTotalFeeAmount(),
                entity.getTotalRepaidAmount(),
                entity.getOutstandingBalance(),
                entity.getStructure(),
                Boolean.TRUE.equals(entity.getConsolidatedBilling()),
                entity.getStatus(),
                entity.getDisbursedAt(),
                entity.getClosedAt(),
                schedule
        );
    }
}
