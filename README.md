# Architecture Case Study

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