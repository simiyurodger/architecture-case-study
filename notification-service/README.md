# Notification Service

Notification Service receives loan events and creates customer notification records.

## Component map

```mermaid
flowchart LR
    MQ[(RabbitMQ)] --> Consumer[Event Consumer]
    Consumer --> Dispatch[Notification Dispatch Service]
    Dispatch --> CustomerRepo[Customer Repository]
    Dispatch --> TemplateRepo[Notification Template Repository]
    Dispatch --> LogRepo[Notification Log Repository]
    CustomerRepo --> DB[(PostgreSQL)]
    TemplateRepo --> DB
    LogRepo --> DB
    Controller[Notification Controller] --> Query[Notification Query Service]
    Query --> LogRepo
    Gateway[API Gateway] --> Controller
```

## Domain flow

The service identifies the event, loads the customer, finds an active template for event, channel, and segment, renders variables, and records the notification.

SMS, email, and push delivery are simulated as provider-ready log entries. Duplicate event ids do not create duplicate notification logs.

## Components

| Component | Responsibility |
|---|---|
| `NotificationController` | Lists notification logs for a customer |
| `LendingEventsNotificationConsumer` | Converts RabbitMQ events into notification variables |
| `NotificationDispatchService` | Selects templates and records notification delivery |
| `NotificationQueryService` | Reads notification logs |
| `NotificationTemplateEntity` | Stores event, channel, segment, and rendered template content |
| `NotificationLogEntity` | Records recipient, rendered content, status, and event idempotency |
| `NotificationQueryRepository` | Finds templates and existing notification logs |
| `NotificationLogCommandRepository` | Persists notification records |
| `RabbitNotificationConfig` | Defines notification queue and loan event bindings |

## Event types

- `loan.disbursed`
- `loan.repaid`
- `loan.installment.overdue`
- `loan.due.reminder`

## APIs

- `GET /api/v1/notifications/customer/{customerId}`

## Run and test

```bash
make notification
mvn test -pl notification-service -Dtest=NotificationServiceIntegrationTest
```
