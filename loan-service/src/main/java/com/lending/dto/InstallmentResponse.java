package com.lending.loan.dto;

import com.lending.data.entity.InstallmentEntity;
import com.lending.data.enums.DomainEnums.InstallmentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record InstallmentResponse(
        UUID id,
        Integer installmentNumber,
        LocalDate dueDate,
        BigDecimal principalDue,
        BigDecimal feeDue,
        BigDecimal paidAmount,
        BigDecimal remainingDue,
        InstallmentStatus status
) {
    public static InstallmentResponse from(InstallmentEntity entity) {
        return new InstallmentResponse(
                entity.getId(),
                entity.getInstallmentNumber(),
                entity.getDueDate(),
                entity.getPrincipalDue(),
                entity.getFeeDue(),
                entity.getPaidAmount(),
                entity.getRemainingDue(),
                entity.getStatus()
        );
    }
}
