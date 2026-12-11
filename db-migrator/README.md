# Database Migrator

Database Migrator starts Flyway migrations and validates the target schema version.

## Component map

```mermaid
flowchart LR
    CLI[Make migrate] --> Migrator[Db Migrator]
    Migrator --> Flyway[Flyway]
    Flyway --> DB[(PostgreSQL)]
    Flyway --> Migrations[SQL Migration Files]
```

## Migration files

Migrations live in `data-lib/src/main/resources/db/migration`:

- `V1`: base lending schema
- `V2`: seed data
- `V3`: due reminder templates
- `V4`: normalized notification event names
- `V5`: audit logs

## Run

```bash
make migrate
```
