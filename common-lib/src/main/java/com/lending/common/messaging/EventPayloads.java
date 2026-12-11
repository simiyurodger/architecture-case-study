package com.lending.common.messaging;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public final class EventPayloads {

    private EventPayloads() {}

    public record LoanDisbursedEvent(
            UUID loanId,
            UUID customerId,
            String loanReference,
            BigDecimal principalAmount,
            BigDecimal totalRepayable,
            String currency,
            LocalDate firstDueDate
    ) {}

    public record LoanRepaidEvent(
            UUID loanId,
            UUID customerId,
            String loanReference,
            BigDecimal amountPaid,
            BigDecimal remainingBalance,
            boolean fullySettled
    ) {}

    public record InstallmentOverdueEvent(
            UUID loanId,
            UUID installmentId,
            UUID customerId,
            String loanReference,
            int installmentNumber,
            BigDecimal overdueAmount,
            LocalDate dueDate
    ) {}

    public record LoanDueReminderEvent(
            UUID loanId,
            UUID installmentId,
            UUID customerId,
            String loanReference,
            int installmentNumber,
            BigDecimal amountDue,
            LocalDate dueDate
    ) {}
}
