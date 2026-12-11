# Product Service

Product Service owns configurable loan products and their fee rules.

## Component map

```mermaid
flowchart LR
    Gateway[API Gateway] --> Controller[Product Controller]
    Controller --> Command[Product Command Service]
    Controller --> Query[Product Query Service]
    Command --> Repository[Product Repositories]
    Query --> Repository
    Query --> Cache[(Redis)]
    Repository --> DB[(PostgreSQL)]
    Command --> Audit[Audit Service]
    Audit --> DB
```

## Domain flow

A product has an amount range, tenure, billing structure, installment count, grace period, write-off period, and fee rules. Product queries use Redis caching for active products and single products.

## Components

| Component | Responsibility |
|---|---|
| `ProductController` | Accepts product and fee configuration requests |
| `ProductCommandService` | Creates and activates or deactivates products |
| `ProductQueryService` | Reads active products and one product |
| `ProductEntity` and `ProductFeeEntity` | Represent product and fee configuration |
| `ProductCommandRepository` | Persists product changes |
| `ProductQueryRepository` | Loads active products with fee rules |
| `RedisCacheConfig` | Defines Redis-backed cache names and serialization |

## APIs

- `POST /api/v1/products`
- `GET /api/v1/products`
- `GET /api/v1/products/{productId}`
- `PATCH /api/v1/products/{productId}/status?active=true`

## Run and test

```bash
make product
mvn test -pl product-service -Dtest=ProductServiceIntegrationTest
```
