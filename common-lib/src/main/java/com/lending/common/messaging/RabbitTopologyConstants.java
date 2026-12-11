package com.lending.common.messaging;

public final class RabbitTopologyConstants {

    private RabbitTopologyConstants() {}

    // Topic Exchanges
    public static final String LENDING_EVENTS_EXCHANGE = "lending.events.topic";
    public static final String LENDING_DLX_EXCHANGE = "lending.events.dlx";

    // Routing Keys
    public static final String RK_LOAN_DISBURSED = "loan.disbursed";
    public static final String RK_LOAN_REPAID = "loan.repaid";
    public static final String RK_LOAN_DEFAULTED = "loan.defaulted";
    public static final String RK_LOAN_DUE_REMINDER = "loan.due.reminder";
    public static final String RK_INSTALLMENT_OVERDUE = "loan.installment.overdue";
    public static final String RK_CUSTOMER_LIMIT_UPDATED = "customer.limit.updated";

    // Consumer Queues
    public static final String QUEUE_CUSTOMER_LIMIT_SYNC = "customer-service.loan-events.q";
    public static final String QUEUE_NOTIFICATION_DISPATCH = "notification-service.all-events.q";
    public static final String QUEUE_DLQ = "lending.events.dlq";
}
