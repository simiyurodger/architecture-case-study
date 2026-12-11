# Architecture Case Study

## What this system does

This project is a Spring Boot lending platform. It supports the main work needed to run a small lending business:

- Onboard customers and maintain credit limits.
- Configure loan products, tenure, billing, and fees.
- Originate loans and create repayment schedules.
- Record repayments and update customer limits.
- Detect overdue loans and apply configured fees.
- Cancel or write off loans.
- Send customer notifications.
- Record audit and operational information.

The application is implemented as cooperating Spring Boot services. A shared PostgreSQL database keeps the case study simple while each module owns a clear business area.

## How the business flow works

A request usually enters through the API Gateway. The gateway applies rate limiting and trace context, then routes the request to the correct service.

1. Customer Service creates a customer and a credit limit.
2. Product Service creates an active loan product and its fee rules.
3. Loan Service checks the customer limit, product rules, and requested amount.
4. Loan Service reserves the principal, creates the loan, and builds the installment schedule.
5. Loan Service writes the loan and a loan-disbursed event to PostgreSQL in one transaction.
6. The outbox relay publishes the event to RabbitMQ.
7. Notification Service receives the event and creates a customer notification.
8. Repayment Service logic inside Loan Service allocates payment to fees and principal.
9. Loan Service closes or updates the loan and releases the repaid principal from the customer limit.
10. The repayment event follows the same outbox and notification flow.

Scheduled loan maintenance finds overdue installments, applies daily or late fees, sends due reminders, and moves eligible loans to written-off status.

## End-to-end flow

```mermaid
sequenceDiagram
    actor Client
    participant Gateway as API Gateway
    participant Customer as Customer Service
    participant Product as Product Service
    participant Loan as Loan Service
    participant DB as PostgreSQL
    participant MQ as RabbitMQ
    participant Notification as Notification Service

    Client->>Gateway: HTTP request
    Gateway->>Gateway: Apply rate limit and correlation ID

    alt Customer request
        Gateway->>Customer: Route customer API
        Customer->>DB: Create or update customer and limit
        DB-->>Customer: Saved customer
        Customer-->>Gateway: Customer response
    else Product request
        Gateway->>Product: Route product API
        Product->>DB: Create or update product and fees
        DB-->>Product: Saved product
        Product-->>Gateway: Product response
    else Loan request
        Gateway->>Loan: Route loan API
        Loan->>DB: Load customer, limit, product, and loan
        DB-->>Loan: Current business data
        Loan->>Loan: Validate, calculate fees, or allocate repayment
        Loan->>DB: Save domain data and outbox event
        DB-->>Loan: Transaction committed
        Loan-->>Gateway: Loan response

        Loan->>MQ: Relay outbox event
        MQ->>Notification: Deliver loan lifecycle event
        Notification->>DB: Find template and record notification
    end

    Gateway-->>Client: HTTP response

    loop Scheduled maintenance
        Loan->>DB: Find overdue or upcoming installments
        DB-->>Loan: Installments
        Loan->>Loan: Apply status and fee rules
        Loan->>DB: Save updates and outbox event
        Loan->>MQ: Publish event
        MQ->>Notification: Deliver reminder or overdue event
    end

    loop Outbox delivery
        Loan->>DB: Claim pending events
        Loan->>MQ: Publish event
        alt Published
            Loan->>DB: Mark event processed
        else Failed
            Loan->>DB: Increase retry count
            MQ->>MQ: Send rejected message to dead-letter queue
        end
    end
```

## Module responsibilities

| Module | Business responsibility |
|---|---|
| `api-gateway` | Public HTTP entry point, routing, rate limiting, fallback, correlation IDs, and security headers |
| `customer-service` | Customer profiles, segments, communication preferences, and credit limits |
| `product-service` | Loan products, tenure, structures, fee rules, and active status |
| `loan-service` | Loan origination, installments, repayments, overdue work, cancellation, write-off, fees, and outbox delivery |
| `notification-service` | Notification template selection, variable rendering, delivery simulation, and notification logs |
| `data-lib` | Shared JPA entities, repositories, migration entities, audit models, and domain enums |
| `common-lib` | Shared exceptions, event envelopes, routing constants, audit support, outbox support, tracing, and AOP logging |
| `db-migrator` | Flyway startup and database migration validation |

## Module documentation

- [API Gateway](/workspaces/architecture-case-study/api-gateway/README.md)
- [Customer Service](/workspaces/architecture-case-study/customer-service/README.md)
- [Product Service](/workspaces/architecture-case-study/product-service/README.md)
- [Loan Service](/workspaces/architecture-case-study/loan-service/README.md)
- [Notification Service](/workspaces/architecture-case-study/notification-service/README.md)
- [Data Library](/workspaces/architecture-case-study/data-lib/README.md)
- [Common Library](/workspaces/architecture-case-study/common-lib/README.md)
- [Database Migrator](/workspaces/architecture-case-study/db-migrator/README.md)

## Architecture and implementation patterns

The project follows a few simple patterns.

- The API Gateway is the only external route to the services.
- Controllers expose REST operations and keep HTTP concerns separate from business logic.
- Command services perform customer, product, and loan changes.
- Query services return read models and avoid write operations.
- `@Transactional` methods keep financial updates and their outbox records together.
- Credit limits use conditional database updates to avoid lost updates.
- Idempotency keys prevent duplicate loan creation.
- Repayment references and outbox event ids provide duplicate protection.
- The transactional outbox prevents a database change from losing its integration event.
- RabbitMQ decouples loan changes from notification processing.
- AOP moves audit and operation logging away from business methods.
- Flyway gives the database a repeatable creation and migration history.
- RFC 9457 Problem Details provide consistent API errors.

## Infrastructure

| Component | Purpose |
|---|---|
| PostgreSQL | Stores customers, products, loans, repayments, fees, notifications, outbox events, and audit logs |
| RabbitMQ | Delivers loan lifecycle events |
| Redis | Supports gateway rate limiting and product caching |
| Zipkin | Receives distributed tracing data |
| Flyway | Applies migrations and seed data |
| Docker Compose | Starts local infrastructure |

This setup is cloud agnostic. It uses standard PostgreSQL, RabbitMQ, Redis, Zipkin, and container dependencies. Service URLs and database settings come from environment variables.

Configuration examples:

| Variable | Purpose |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | PostgreSQL connection |
| `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USER`, `RABBITMQ_PASS` | RabbitMQ connection |
| `REDIS_HOST`, `REDIS_PORT` | Redis connection |
| `ZIPKIN_URL` | Tracing collector |
| `CUSTOMER_SERVICE_URL`, `PRODUCT_SERVICE_URL`, `LOAN_SERVICE_URL`, `NOTIFICATION_SERVICE_URL` | Gateway downstream URLs |

## Cross-cutting concerns

### Correlation and tracing

Requests can include `X-Correlation-Id`. The gateway creates one when it is missing and returns it in the response. The trace filter returns `X-Trace-Id` when tracing is active.

### Structured logging

Logs use JSON with timestamp, level, service, logger, correlation ID, trace ID, operation outcome, and duration.

Do not log passwords, authentication tokens, full phone numbers, email addresses, payment references, or rendered notification content.

### Audit trail

The `audit_logs` table records operation, entity, old and new values, correlation ID, and time.

Audits cover customer changes, limit adjustments, product changes, loan origination, repayment, cancellation, and write-off.

### Health and metrics

Each service exposes:

- `/actuator/health`
- `/actuator/health/liveness`
- `/actuator/health/readiness`
- `/actuator/metrics`

The gateway also exposes Swagger UI and OpenAPI:

- `http://localhost:8080/swagger-ui.html`
- `http://localhost:8080/v3/api-docs`

### Reconciliation

The loan service runs a reconciliation job every day at 01:30. It checks for pending outbox events and loan balance mismatches.

The check warns in logs. Future environments can route these logs to a monitoring or alert system.

### Backup and restore

PostgreSQL stores local data in the `lending_pgdata` Docker volume.

Create a backup:

```bash
docker exec lending-postgres pg_dump -U lending_user -d lending_db -Fc > lending-db.dump
```

Restore to an empty database:

```bash
docker exec -i lending-postgres pg_restore -U lending_user -d lending_db --clean --if-exists < lending-db.dump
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

## REST Client quick tests

The VS Code REST Client file at [lending-platform.http](/workspaces/architecture-case-study/lending-platform.http) covers the complete happy-path flow:

- Infrastructure and service health
- OpenAPI and gateway routes
- Customer create, read, update, and limit adjustment
- Product create, read, deactivate, and reactivate
- Loan create, replay, read, excess-limit rejection, and repayment
- Notification retrieval
- Gateway fallback

Start the infrastructure and services, open the file in VS Code, and send each request individually.

## Quality gates

The test suite is split by speed and purpose.

| Gate | Purpose | Location | Command |
|---|---|---|---|
| Unit | Check calculations and event behavior | `common-lib/src/test`, `loan-service/src/test` | `make test-unit` |
| Integration | Check PostgreSQL-backed Spring behavior | Service and migrator test folders | `make test-integration` |
| Gateway | Check fallback and route configuration | `api-gateway/src/test` | `mvn test -pl api-gateway -Dtest=FallbackControllerTest,RouteConfigurationTest` |
| Build | Compile every module | Repository root | `make build` |
| Acceptance | Exercise the complete API flow | `api-gateway/src/test/java/com/lending/gateway/e2e` | `make test-e2e` |
| Static analysis | Find Java code risks | GitHub Actions CodeQL | Automated |
| Dependency CVE check | Check Maven dependencies against known vulnerabilities | OWASP Dependency-Check | `make dependency-check` |

## Continuous integration

Pushes to `main` and pull requests run GitHub Actions in four stages:

1. Compile every Maven module.
2. Run common and loan unit tests.
3. Run migration and service integration tests.
4. Start Docker infrastructure and all services, then run the end-to-end acceptance suite.

The build stage creates and stores the project Maven packages for the acceptance job. Unit and integration jobs use Maven reactor dependencies and do not need downloaded build artifacts.

Before these stages, the workflow runs OWASP dependency checks. Enable GitHub CodeQL default setup in repository settings for static analysis. Pull requests also run GitHub dependency review for newly introduced high-severity vulnerabilities.

The workflow is in [.github/workflows/ci.yml](/workspaces/architecture-case-study/.github/workflows/ci.yml). It runs on every push to `main`, so direct pushes receive the same build and test protection. Pull requests run the same checks plus dependency review. To require checks before merging pull requests, enable branch protection for `main`.

Run unit tests:

```bash
make test-unit
```

Run integration tests:

```bash
make infra-up
make test-integration
```

Integration tests use isolated PostgreSQL Testcontainers. Docker must be running.

Run all Maven tests:

```bash
mvn test
```

## Run locally

Requirements:

- Java 21
- Maven
- Docker and Docker Compose

Start infrastructure:

```bash
make infra-up
```

Build the project:

```bash
make build
```

Run all services:

```bash
make run-all
```

Run the acceptance suite after infrastructure and services are ready:

```bash
make test-e2e
```

Stop services:

```bash
make stop-all
```

Stop infrastructure:

```bash
make infra-down
```
