package com.lending.data.enums;

public final class DomainEnums {
    private DomainEnums() {}

    public enum TenureUnit { DAYS, MONTHS }
    public enum LoanStructure { LUMP_SUM, INSTALLMENTS }
    public enum LoanStatus { OPEN, CLOSED, CANCELLED, OVERDUE, WRITTEN_OFF }
    public enum InstallmentStatus { PENDING, PARTIAL, PAID, OVERDUE }
    public enum FeeType { SERVICE_FEE, DAILY_FEE, LATE_FEE }
    public enum CalculationType { FIXED, PERCENTAGE }
    public enum FeeTiming { ORIGINATION, POST_DISBURSEMENT, DAILY_ACCRUAL, OVERDUE }
    public enum Channel { SMS, EMAIL, PUSH }
    public enum OutboxStatus { PENDING, PROCESSED, FAILED }
}
