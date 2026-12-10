.PHONY: infra-up infra-down migrate build customer product loan notification gateway run-all stop-all test-e2e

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

test-e2e:
	mvn test -pl api-gateway -Dgroups=e2e
