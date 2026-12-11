# API Gateway

The API Gateway is the public entry point for the lending platform. It routes HTTP requests to the downstream services and applies rate limiting, tracing, correlation IDs, fallback behavior, and security headers.

## Component map

```mermaid
flowchart LR
    Client[HTTP client] --> Gateway[API Gateway]
    Gateway --> Redis[(Redis)]
    Gateway --> Customer[Customer Service]
    Gateway --> Product[Product Service]
    Gateway --> Loan[Loan Service]
    Gateway --> Notification[Notification Service]
    Gateway --> Fallback[Fallback Controller]
    Gateway --> Zipkin[Zipkin]
```

## Main responsibilities

- Route `/api/v1/customers/**` to Customer Service.
- Route `/api/v1/products/**` to Product Service.
- Route `/api/v1/loans/**` to Loan Service.
- Route `/api/v1/notifications/**` to Notification Service.
- Limit requests with Redis-backed rate limiting.
- Return `/fallback` when a downstream service is unavailable.
- Add correlation and security headers.
- Export trace data to Zipkin.

## Components

| Component | Responsibility |
|---|---|
| `ApiGatewayApplication` | Starts the Spring Cloud Gateway application |
| `application.yml` routes | Maps public API paths to downstream service addresses |
| `GatewayCorrelationSecurityFilter` | Adds correlation IDs and safe response headers |
| `GatewayCrossCuttingConfig` | Defines gateway OpenAPI metadata |
| `FallbackController` | Returns an RFC 9457 service unavailable response |
| Redis route limiter | Blocks requests over the configured gateway limit |
| Resilience4j circuit breaker | Sends failed downstream calls to the fallback |

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `CUSTOMER_SERVICE_URL` | `http://localhost:8081` | Customer route |
| `PRODUCT_SERVICE_URL` | `http://localhost:8082` | Product route |
| `LOAN_SERVICE_URL` | `http://localhost:8083` | Loan route |
| `NOTIFICATION_SERVICE_URL` | `http://localhost:8084` | Notification route |
| `REDIS_HOST` | `localhost` | Rate limiter Redis |
| `REDIS_PORT` | `6379` | Redis port |
| `ZIPKIN_URL` | `http://localhost:9411/api/v2/spans` | Trace collector |

## Run

```bash
make gateway
```

Tests:

```bash
mvn test -pl api-gateway -Dtest=FallbackControllerTest,RouteConfigurationTest
```
