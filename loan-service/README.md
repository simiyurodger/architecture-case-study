# Loan Service

Loan Service owns loan origination, repayment, schedules, fees, overdue work, cancellation, and write-off.

## Component map

```mermaid
flowchart LR
    Gateway[API Gateway] --> Controller[Loan Controller]
    Controller --> Command[Loan Command Service]
    Controller --> Query[Loan Query Service]
    Command --> CustomerRepo[Customer Repositories]
    Command --> ProductRepo[Product Repositories]
    Command --> LoanRepo[Loan Repositories]
    Command --> Outbox[Outbox Repository]
    Command --> Audit[Audit Service]
    CustomerRepo --> DB[(PostgreSQL)]
    ProductRepo --> DB
    LoanRepo --> DB
    Outbox --> DB
    Audit --> DB
    Outbox --> Relay[Outbox Relay]
    Relay --> MQ[(RabbitMQ)]
    Scheduler[Loan Maintenance Scheduler] --> LoanRepo
    Scheduler --> Outbox
```

## Domain flow

Origination loads the customer and product, validates limits, reserves principal, calculates fees, creates installments, and stores a loan-disbursed outbox event.

Repayment allocates payment to fees first and principal second. It closes a fully repaid loan and releases the principal part of the used limit.

Scheduled work handles overdue installments, late fees, daily fees, due reminders, reconciliation, cancellation, and write-off.

## Components

| Component | Responsibility |
|---|---|
| `LoanController` | Accepts origination, repayment, lookup, cancellation, and write-off requests |
| `LoanCommandService` | Performs loan state and financial updates |
| `LoanQueryService` | Reads loan records and schedules |
| `OriginateLoanRequest` and `RecordRepaymentRequest` | Validate public loan input |
| `LoanEntity` and `InstallmentEntity` | Represent loan state and repayment schedules |
| `LoanCommandRepository` | Persists loan changes |
| `LoanQueryRepository` | Loads loans, past-due installments, and active schedules |
| `CustomerCommandRepository` | Atomically reserves and releases customer principal |
| `OutboxEventCommandRepository` | Claims and publishes transactional outbox events |
| `LoanOutboxRelayScheduler` | Publishes pending loan events to RabbitMQ |
| `OverdueInstallmentScheduler` | Marks overdue loans, applies fees, sends reminders, reconciles, and writes off eligible loans |
| `FeeCalculator` | Calculates fixed or percentage fee amounts |

## APIs

- `POST /api/v1/loans`
- `GET /api/v1/loans/{loanId}`
- `GET /api/v1/loans/reference/{reference}`
- `GET /api/v1/loans/customer/{customerId}`
- `POST /api/v1/loans/{loanId}/repayments`
- `POST /api/v1/loans/{loanId}/cancel`
- `POST /api/v1/loans/{loanId}/write-off`

## Run and test

```bash
make loan
mvn test -pl loan-service -Dtest=LoanServiceIntegrationTest,FeeCalculatorTest
```
