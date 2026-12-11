# Customer Service

Customer Service owns customer profiles and credit limits.

## Component map

```mermaid
flowchart LR
    Gateway[API Gateway] --> Controller[Customer Controller]
    Controller --> Command[Customer Command Service]
    Controller --> Query[Customer Query Service]
    Command --> Repository[Customer Repositories]
    Query --> Repository
    Repository --> DB[(PostgreSQL)]
    MQ[(RabbitMQ)] --> Consumer[Loan Events Consumer]
    Consumer --> Command
    Command --> Audit[Audit Service]
    Audit --> DB
```

## Domain flow

A customer has a profile and one credit limit. Customer creation inserts both together. Limit adjustment rejects a maximum limit lower than the currently utilized amount.

Loan disbursed and repaid events were historically used to update limits. The loan service now reserves and releases credit in the same database transaction.

## Components

| Component | Responsibility |
|---|---|
| `CustomerController` | Accepts customer profile and limit API requests |
| `CustomerCommandService` | Creates, updates, and adjusts customer records |
| `CustomerQueryService` | Reads customer profiles and lists customers |
| `CustomerEntity` and `CustomerLoanLimitEntity` | Represent customer and limit state |
| `CustomerCommandRepository` | Performs customer writes and atomic limit updates |
| `CustomerQueryRepository` | Reads customers and available limits |
| `LoanEventsConsumer` | Receives loan events for compatibility and logs duplicate or unhandled events |
| `RabbitConsumerConfig` | Defines customer event queues, exchange bindings, and JSON conversion |

## APIs

- `POST /api/v1/customers`
- `GET /api/v1/customers`
- `GET /api/v1/customers/{customerId}`
- `PUT /api/v1/customers/{customerId}`
- `PATCH /api/v1/customers/{customerId}/limit`

## Run and test

```bash
make customer
mvn test -pl customer-service -Dtest=CustomerServiceIntegrationTest
```
