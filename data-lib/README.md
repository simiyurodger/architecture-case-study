# Data Library

Data Library contains the shared JPA entities and repositories used by the Spring Boot services.

## Domain relationships

```mermaid
erDiagram
    CUSTOMER ||--o| CUSTOMER_LOAN_LIMIT : has
    CUSTOMER ||--o{ LOAN : owns
    PRODUCT ||--o{ PRODUCT_FEE : defines
    PRODUCT ||--o{ LOAN : supports
    LOAN ||--o{ INSTALLMENT : schedules
    LOAN ||--o{ REPAYMENT : receives
    LOAN ||--o{ FEE_LEDGER : accrues
    LOAN ||--o{ OUTBOX_EVENT : publishes
    CUSTOMER ||--o{ NOTIFICATION_LOG : receives
    NOTIFICATION_TEMPLATE ||--o{ NOTIFICATION_LOG : renders
```

## Main entities

- Customer and customer limit
- Product and product fee
- Loan and installment
- Repayment and fee ledger
- Notification template and notification log
- Outbox event
- Audit log

The data library also owns reusable repositories for commands and queries. Services keep business logic in service classes and use repositories for database access.

## Components

| Component | Responsibility |
|---|---|
| `entity` | JPA models for customers, limits, products, fees, loans, installments, repayments, notifications, outbox, and audit |
| `enums` | Shared loan, fee, status, channel, and calculation values |
| `repository/query` | Read-oriented repositories for loans, customers, products, fees, and notifications |
| `repository/command` | Write-oriented repositories for loans, limits, repayments, fees, notifications, outbox, and audit |
| `db/migration` | Flyway schema and seed migrations |
