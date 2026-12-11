# Common Library

Common Library contains behavior shared across modules.

## Component map

```mermaid
flowchart LR
    Service[Business Service] --> Audit[Audit Aspect]
    Service --> Logging[Operation Logging Aspect]
    Service --> Exceptions[Exception Handler]
    Audit --> AuditService[Audit Service]
    AuditService --> DB[(PostgreSQL)]
    HTTP[HTTP Request] --> TraceFilter[Trace ID Filter]
    TraceFilter --> Service
    Outbox[Outbox Relay] --> MQ[(RabbitMQ)]
    Outbox --> DB
    Envelope[Domain Event Envelope] --> Outbox
```

## Shared responsibilities

- RFC 9457 problem responses
- Trace and correlation metadata
- JSON logging configuration
- Audit operation annotation and aspect
- Service operation outcome logging
- Domain event envelope
- RabbitMQ routing constants
- Transactional outbox relay

## Components

| Component | Responsibility |
|---|---|
| `GlobalProblemDetailHandler` | Converts business and validation failures to RFC 9457 responses |
| `TraceIdResponseFilter` | Creates correlation IDs and returns trace or correlation headers |
| `AuditOperation` | Marks a service method as an audited operation |
| `AuditAspect` | Writes successful audited operations to the audit log |
| `AuditLogService` | Serializes and persists audit records |
| `ServiceOperationLoggingAspect` | Records service outcome and duration without request or response bodies |
| `DomainEventEnvelope` | Gives RabbitMQ events an id, type, aggregate, trace, timestamp, and payload |
| `RabbitTopologyConstants` | Defines exchange names, routing keys, and queue names |
| `AbstractOutboxRelay` | Claims, publishes, retries, and marks outbox events |
