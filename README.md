# Architecture Case Study

## Project overview

This project is a Spring Boot lending platform built as cooperating microservices:

- API Gateway receives external HTTP requests and routes them to downstream services.
- Customer Service manages customer profiles and credit limits.
- Product Service manages loan products and fee rules.
- Loan Service creates loans, schedules installments, records repayments, and runs loan maintenance jobs.
- Notification Service renders and records customer notifications.
- PostgreSQL stores the application data.
- RabbitMQ delivers loan lifecycle events.
- Redis supports gateway rate limiting and product caching.
- Zipkin receives distributed trace data.
- Flyway creates and migrates the database schema.

## End-to-end flow

The sequence diagram covers the main happy paths and background processes.

```mermaid
sequenceDiagram
    actor Client
    participant Gateway as API Gateway
    participant Redis
    participant Customer as Customer Service
    participant Product as Product Service
    participant Loan as Loan Service
    participant DB as PostgreSQL
    participant MQ as RabbitMQ
    participant Notification as Notification Service
    participant Zipkin

    rect rgb(245, 247, 250)
        Note over Client,Zipkin: Request handling and tracing
        Client->>Gateway: HTTP API request
        Gateway->>Redis: Read or update rate limit
        Redis-->>Gateway: Rate limit result
        alt Limit exceeded
            Gateway-->>Client: 429 Too Many Requests
        else Limit allowed
            Gateway->>Gateway: Add trace context
            Gateway-->>Zipkin: Export trace
        end
    end

    rect rgb(240, 248, 255)
        Note over Client,DB: Customer creation
        Gateway->>Customer: POST /api/v1/customers
        Customer->>DB: Validate duplicate email and phone
        DB-->>Customer: No duplicate
        Customer->>DB: Insert customer and loan limit
        DB-->>Customer: Customer saved
        Customer-->>Gateway: 201 CustomerProfileResponse
        Gateway-->>Client: 201 CustomerProfileResponse
    end

    rect rgb(248, 245, 255)
        Note over Client,DB: Product creation
        Gateway->>Product: POST /api/v1/products
        Product->>DB: Check product code
        DB-->>Product: Code is available
        Product->>DB: Insert product and fee rules
        DB-->>Product: Product saved
        Product-->>Gateway: 201 LoanProductResponse
        Gateway-->>Client: 201 LoanProductResponse
    end

    rect rgb(242, 250, 245)
        Note over Client,MQ: Loan origination
        Client->>Gateway: POST /api/v1/loans with Idempotency-Key
        Gateway->>Loan: Forward originate loan request

        alt Idempotency key already exists
            Loan->>DB: Find loan by idempotency key
            DB-->>Loan: Existing loan
            Loan-->>Gateway: 201 Existing LoanResponse
            Gateway-->>Client: 201 Existing LoanResponse
        else New idempotency key
            Loan->>DB: Load customer and limit
            DB-->>Loan: Customer and available limit
            Loan->>DB: Load active product and fees
            DB-->>Loan: Product and fee rules
            Loan->>Loan: Validate amount and available limit
            alt Validation fails
                Loan-->>Gateway: 422 ProblemDetail
                Gateway-->>Client: 422 ProblemDetail
            else Validation succeeds
                Loan->>DB: Atomically reserve principal amount
                DB-->>Loan: Reservation confirmed
                Loan->>Loan: Calculate origination fees
                Loan->>Loan: Build lump-sum or installment schedule
                Loan->>DB: Insert loan and installments
                Loan->>DB: Insert origination fee ledger entry
                Loan->>DB: Insert loan.disbursed outbox event
                DB-->>Loan: Loan transaction committed
                Loan-->>Gateway: 201 LoanResponse
                Gateway-->>Client: 201 LoanResponse
            end
        end

        Loan->>MQ: Relay loan.disbursed outbox event
        MQ->>Notification: Deliver loan.disbursed event
        Notification->>DB: Find customer and matching template
        DB-->>Notification: Customer and template
        Notification->>DB: Record sent notification with event idempotency
        DB-->>Notification: Notification recorded
    end

    rect rgb(255, 248, 238)
        Note over Client,MQ: Repayment
        Client->>Gateway: POST /api/v1/loans/{loanId}/repayments
        Gateway->>Loan: Forward repayment request
        Loan->>DB: Load loan and installments
        DB-->>Loan: Loan and schedule
        Loan->>Loan: Validate status, currency, and overpayment
        Loan->>Loan: Allocate payment to fees, then principal
        Loan->>DB: Update installments and loan
        Loan->>DB: Insert repayment record
        Loan->>DB: Release principal from utilized limit
        Loan->>DB: Insert loan.repaid outbox event
        DB-->>Loan: Repayment transaction committed
        Loan-->>Gateway: 200 Updated LoanResponse
        Gateway-->>Client: 200 Updated LoanResponse

        Loan->>MQ: Relay loan.repaid outbox event
        MQ->>Notification: Deliver loan.repaid event
        Notification->>DB: Render repayment acknowledgement
        DB-->>Notification: Notification recorded
    end

    rect rgb(255, 243, 243)
        Note over Loan,Notification: Scheduled loan maintenance
        loop Every 15 minutes
            Loan->>DB: Find overdue installments
            DB-->>Loan: Past-due installments
            Loan->>Loan: Mark installments overdue
            Loan->>Loan: Apply configured late fees
            Loan->>DB: Save overdue state and fee ledger entries
            Loan->>DB: Insert loan.installment.overdue outbox event
            DB-->>Loan: Maintenance transaction committed
            Loan->>MQ: Relay overdue event
            MQ->>Notification: Deliver overdue event
            Notification->>DB: Record overdue notification
        end

        loop Once per day
            Loan->>DB: Find active installments
            DB-->>Loan: Active installments
            Loan->>Loan: Apply configured daily fees once per day
            Loan->>DB: Update installment and loan balances
            Loan->>DB: Insert fee ledger entry
        end

        loop Every day
            Loan->>DB: Find installments due in three days
            DB-->>Loan: Upcoming installments
            Loan->>DB: Insert loan.due.reminder outbox event
            Loan->>MQ: Relay due reminder event
            MQ->>Notification: Deliver due reminder event
            Notification->>DB: Record due reminder
        end
    end

    rect rgb(250, 250, 250)
        Note over Loan,DB: Cancellation and write-off
        Client->>Gateway: POST cancel or write-off
        Gateway->>Loan: Forward lifecycle command
        alt Cancel
            Loan->>DB: Validate loan is open
            Loan->>DB: Change status to CANCELLED and release limit
        else Write-off
            Loan->>DB: Validate overdue status and write-off date
            Loan->>DB: Change status to WRITTEN_OFF and release limit
        end
        DB-->>Loan: Lifecycle change committed
        Loan-->>Gateway: Updated LoanResponse
        Gateway-->>Client: Updated LoanResponse
    end

    rect rgb(247, 247, 247)
        Note over Loan,MQ: Reliable event delivery
        Loan->>DB: Store event in outbox transaction
        Loan->>DB: Claim pending outbox batch
        loop Until published or retry limit
            Loan->>MQ: Publish event with routing key
            alt Publish succeeds
                MQ-->>Loan: Broker acknowledgement
                Loan->>DB: Mark event PROCESSED
            else Publish or consumer fails
                Loan->>DB: Increment retry count
                MQ->>MQ: Use dead-letter exchange for rejected messages
            end
        end
    end
```

## Project structure

```text
api-gateway
common-lib
customer-service
data-lib
db-migrator
loan-service
notification-service
product-service
```

- `api-gateway` owns routing, rate limiting, circuit breaker fallback, and external HTTP entry.
- `customer-service` owns customer profiles and credit limit commands.
- `product-service` owns loan product and fee configuration.
- `loan-service` owns loan state, installments, repayments, and scheduled maintenance.
- `notification-service` owns template lookup, rendering, and notification logs.
- `data-lib` owns JPA entities and shared repositories.
- `common-lib` owns shared exceptions, event envelopes, routing constants, outbox support, and web tracing.
- `db-migrator` owns Flyway startup and migration validation.

## Implementation patterns

- Stateless REST controllers expose service operations.
- `@Transactional` services keep loan, repayment, limit, and outbox writes in the same database transaction.
- Shared repositories in `data-lib` keep database access consistent across services.
- Transactional outbox events prevent a database change from being lost when RabbitMQ is unavailable.
- Idempotency keys prevent duplicate loan creation.
- Outbox event ids and notification log ids prevent duplicate notification delivery.
- Atomic SQL updates reserve and release credit limits without separate read-modify-write logic.
- Scheduled jobs perform overdue checks, daily fees, due reminders, and outbox delivery.
- Domain events connect services without making them wait for a synchronous call.
- Problem Details responses provide a consistent format for business and validation errors.
- Structured API routes keep service ownership clear behind the gateway.

## Infrastructure

| Component | Purpose |
|---|---|
| PostgreSQL | Stores customers, products, loans, repayments, notifications, and outbox events |
| RabbitMQ | Routes loan lifecycle events to customer and notification queues |
| Redis | Supports API gateway rate limiting and product caching |
| Zipkin | Collects distributed tracing data |
| Flyway | Applies database migrations and seed data |
| Docker Compose | Starts local infrastructure services |

## Cross-cutting operations

### Structured logging

Application logs are written as JSON with:

- Timestamp
- Service and logger name
- Log level
- Trace ID
- Correlation ID
- Operation context

Never add passwords, authentication tokens, full phone numbers, email addresses, payment references, or rendered notification content to logs.

Every API request can supply `X-Correlation-Id`. The API Gateway creates one when it is missing and returns it in the response. Downstream services also return `X-Trace-Id` where tracing is active.

### Audit trail

The `audit_logs` table records:

- Operation
- Entity type and entity ID
- Optional old and new values
- Correlation ID
- Timestamp

Audit records are written for customer creation and limit changes, loan origination and repayment, cancellation, and write-off. They should not contain secrets or unmasked personal information.

Auditing and service operation logging are implemented with Spring AOP. Business methods declare an `AuditOperation`, while an aspect writes the audit record after successful completion. A separate service aspect records operation name, outcome, and duration without request arguments or response bodies. HTTP correlation and trace IDs are handled at the web boundary.

### API contract

The API Gateway exposes Swagger UI and OpenAPI documentation at:

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

The API contract should remain in sync with controller validation rules and RFC 9457 error responses.

### Health and metrics

All services expose:

- `/actuator/health`
- `/actuator/health/liveness`
- `/actuator/health/readiness`
- `/actuator/metrics`

The same health endpoints work locally, in containers, and on Kubernetes or traditional hosts.

### Reconciliation

The loan service runs a reconciliation check every day at 01:30. It reports:

- Pending transactional outbox events
- Open or overdue loans whose outstanding balance differs from their installment balances

Reconciliation findings are logged as warnings and should be monitored by an operations alert or log collector.

### Configuration

Use environment variables instead of provider-specific SDKs or configuration:

| Variable | Purpose |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | PostgreSQL connection |
| `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USER`, `RABBITMQ_PASS` | RabbitMQ connection |
| `REDIS_HOST`, `REDIS_PORT` | Redis connection |
| `ZIPKIN_URL` | Optional tracing collector |
| `CUSTOMER_SERVICE_URL`, `PRODUCT_SERVICE_URL`, `LOAN_SERVICE_URL`, `NOTIFICATION_SERVICE_URL` | Gateway downstream URLs |

This setup runs on Docker Compose, another container platform, or an on-premise host as long as these standard dependencies are available.

### Backup and restore

PostgreSQL data is stored in the `lending_pgdata` Docker volume.

Create a logical backup:

```bash
docker exec lending-postgres pg_dump -U lending_user -d lending_db -Fc > lending-db.dump
```

Restore it to an empty database:

```bash
docker exec -i lending-postgres pg_restore -U lending_user -d lending_db --clean --if-exists < lending-db.dump
```

In production, schedule backups, encrypt backup files, test restores regularly, and store copies outside the database host.

## Quality gates

Quality gates should catch problems as early as possible. Fast checks run during development. Acceptance checks run after all services are ready.

### Shift-left checks

These checks give quick feedback while changing a module.

| Gate | Why it is needed | Location | Command |
|---|---|---|---|
| Unit tests | Check individual calculations and event behavior without external infrastructure | `common-lib/src/test`, `loan-service/src/test` | `make test-unit` |
| Integration tests | Verify Spring configuration and PostgreSQL-backed behavior with real dependencies | `customer-service/src/test`, `product-service/src/test`, `loan-service/src/test`, `notification-service/src/test`, `db-migrator/src/test` | `make test-integration` |
| API gateway tests | Verify fallback responses and route configuration | `api-gateway/src/test` | `mvn test -pl api-gateway -Dtest=FallbackControllerTest,RouteConfigurationTest` |
| Compilation | Catch source and dependency errors across every module | All Maven modules | `make build` |

Run unit tests while developing:

```bash
make test-unit
```

Run integration tests while developing:

```bash
make infra-up
make test-integration
```

Integration tests use Testcontainers to start isolated PostgreSQL containers, so Docker must be running. They do not depend on the shared local infrastructure started by `make infra-up`, but starting the infrastructure is harmless.

Run every module test locally:

```bash
mvn test
```

### Acceptance gate

The end-to-end suite validates the complete business flow through the API Gateway.

It covers customer creation, product creation, loan origination, repayment, credit limit updates, and notifications. This suite should run after all five application services and the infrastructure are available.

Start infrastructure and services:

```bash
make infra-up
make run-all
```

Run the acceptance suite:

```bash
make test-e2e
```

Stop the services and infrastructure:

```bash
make stop-all
make infra-down
```

Run the acceptance suite only after the shift-left checks pass. In a CI pipeline, the recommended order is:

1. Compile and build.
2. Run unit tests.
3. Run integration tests.
4. Start infrastructure and services.
5. Run API gateway and end-to-end acceptance tests.

## Run locally

Requirements:

- Java 21
- Maven
- Docker and Docker Compose

Start the infrastructure:

```bash
docker compose up -d
```

Build the application:

```bash
mvn clean install
```

Run the services:

```bash
make run-all
```

Stop the services:

```bash
make stop-all
```

## API

The API Gateway runs on port 8080:

- Customers: `http://localhost:8080/api/v1/customers`
- Products: `http://localhost:8080/api/v1/products`
- Loans: `http://localhost:8080/api/v1/loans`
- Notifications: `http://localhost:8080/api/v1/notifications`

Important loan operations:

- Create a loan: `POST /api/v1/loans`
- Repay a loan: `POST /api/v1/loans/{loanId}/repayments`
- Cancel a loan: `POST /api/v1/loans/{loanId}/cancel`
- Write off a loan: `POST /api/v1/loans/{loanId}/write-off`

## E2E tests

Start the infrastructure and all services, then run:

```bash
make test-e2e
```
