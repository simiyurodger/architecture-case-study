.PHONY: infra-up infra-down migrate build customer product loan notification gateway run-all stop-all test-unit test-integration test-e2e dependency-check

infra-up:
	docker compose up -d

infra-down:
	docker compose down

migrate:
	mvn spring-boot:run -pl db-migrator

build:
	mvn clean install -DskipTests

customer:
	mvn spring-boot:run -pl customer-service

product:
	mvn spring-boot:run -pl product-service

loan:
	mvn spring-boot:run -pl loan-service

notification:
	mvn spring-boot:run -pl notification-service

gateway:
	mvn spring-boot:run -pl api-gateway

run-all:
	mvn spring-boot:run -pl customer-service & \
	mvn spring-boot:run -pl product-service & \
	mvn spring-boot:run -pl loan-service & \
	mvn spring-boot:run -pl notification-service & \
	mvn spring-boot:run -pl api-gateway & \
	wait

stop-all:
	pkill -f "spring-boot:run" || true

test-unit:
	mvn test -pl common-lib -Dtest=DomainEventEnvelopeTest && \
	mvn test -pl loan-service -Dtest=FeeCalculatorTest

test-integration:
	mvn test -pl db-migrator -Dtest=SchemaValidationTest && \
	mvn test -pl customer-service -Dtest=CustomerServiceIntegrationTest && \
	mvn test -pl product-service -Dtest=ProductServiceIntegrationTest && \
	mvn test -pl notification-service -Dtest=NotificationServiceIntegrationTest && \
	mvn test -pl loan-service -Dtest=LoanServiceIntegrationTest && \
	mvn test -pl api-gateway -Dtest=FallbackControllerTest,RouteConfigurationTest

test-e2e:
	mvn test -pl api-gateway -Dgroups=e2e

dependency-check:
	mvn org.owasp:dependency-check-maven:12.1.0:check -DfailBuildOnCVSS=7
