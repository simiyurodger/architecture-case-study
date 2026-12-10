package com.lending.gateway.e2e;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.config.JsonConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.path.json.config.JsonPathConfig;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.*;

@Tag("e2e")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class LendingPlatformE2ETest {

    private static UUID customerId;
    private static UUID productId;
    private static UUID loanId;
    private static String loanReference;
    private static BigDecimal totalRepayable;

    @BeforeAll
    static void setup() {
        RestAssured.baseURI = System.getProperty("gateway.url", "http://localhost");
        RestAssured.port = Integer.parseInt(System.getProperty("gateway.port", "8080"));
        RestAssured.config = RestAssuredConfig.config()
                .jsonConfig(JsonConfig.jsonConfig().numberReturnType(JsonPathConfig.NumberReturnType.BIG_DECIMAL));
    }

    @Test
    @Order(1)
    @DisplayName("1. Should onboard customer with initial KES loan limit through API Gateway")
    void shouldCreateCustomerProfile() {
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);
        String phone = "+2547" + String.format("%08d", Math.abs(uniqueSuffix.hashCode()) % 100_000_000);

        Map<String, Object> request = Map.of(
                "fullName", "Amina Otieno " + uniqueSuffix,
                "email", "amina." + uniqueSuffix + "@example.co.ke",
                "phoneNumber", phone,
                "segment", "RETAIL",
                "creditScore", 740,
                "consolidatedBillingDay", 25,
                "preferredChannel", "SMS",
                "initialMaxLimit", 100000.00,
                "currency", "KES"
        );

        String id = given()
                .contentType(ContentType.JSON)
                .header("X-Api-Client", "e2e-test-runner")
                .body(request)
        .when()
                .post("/api/v1/customers")
        .then()
                .statusCode(201)
                .header("X-Trace-Id", notNullValue())
                .body("loanLimit.maxLimit", comparesEqualTo(new BigDecimal("100000.00")))
                .body("loanLimit.utilizedLimit", equalTo(0))
                .extract()
                .path("id");

        customerId = UUID.fromString(id);
        assertThat(customerId).isNotNull();
    }

    @Test
    @Order(2)
    @DisplayName("2. Should create loan product with origination fee and serve from Redis cache")
    void shouldCreateAndFetchLoanProduct() {
        String code = "E2E-BIASHARA-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        Map<String, Object> fee = Map.of(
                "feeType", "SERVICE_FEE",
                "calculationType", "PERCENTAGE",
                "amount", 5.00,
                "applicationTiming", "ORIGINATION",
                "daysAfterDue", 0
        );

        Map<String, Object> request = Map.ofEntries(
                Map.entry("code", code),
                Map.entry("name", "Biashara Quick Working Capital"),
                Map.entry("description", "30-day working capital facility"),
                Map.entry("currency", "KES"),
                Map.entry("minAmount", 5000.00),
                Map.entry("maxAmount", 150000.00),
                Map.entry("tenureValue", 30),
                Map.entry("tenureUnit", "DAYS"),
                Map.entry("defaultStructure", "INSTALLMENTS"),
                Map.entry("installmentCount", 2),
                Map.entry("gracePeriodDays", 3),
                Map.entry("writeOffDays", 90),
                Map.entry("fees", List.of(fee))
        );

        String id = given()
                .contentType(ContentType.JSON)
                .body(request)
        .when()
                .post("/api/v1/products")
        .then()
                .statusCode(201)
                .body("code", equalTo(code))
                .body("fees", hasSize(1))
                .extract()
                .path("id");

        productId = UUID.fromString(id);

        given()
        .when()
                .get("/api/v1/products/{productId}", productId)
        .then()
                .statusCode(200)
                .body("id", equalTo(productId.toString()));
    }

    @Test
    @Order(3)
    @DisplayName("3. Should originate loan idempotently and reject requests exceeding credit limit")
    void shouldOriginateLoanIdempotently() {
        String idempotencyKey = "idem-loan-" + UUID.randomUUID();
        Map<String, Object> originateReq = Map.of(
                "customerId", customerId,
                "productId", productId,
                "principalAmount", 40000.00,
                "consolidatedBilling", true
        );

        var firstResponse = given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", idempotencyKey)
                .body(originateReq)
        .when()
                .post("/api/v1/loans")
        .then()
                .statusCode(201)
                .body("status", equalTo("OPEN"))
                .body("principalAmount", comparesEqualTo(new BigDecimal("40000.00")))
                .body("totalFeeAmount", comparesEqualTo(new BigDecimal("2000.00")))
                .body("outstandingBalance", comparesEqualTo(new BigDecimal("42000.00")))
                .body("installments", hasSize(2))
                .extract();

        loanId = UUID.fromString(firstResponse.path("id"));
        loanReference = firstResponse.path("loanReference");
        totalRepayable = new BigDecimal(firstResponse.path("outstandingBalance").toString());

        String replayId = given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", idempotencyKey)
                .body(originateReq)
        .when()
                .post("/api/v1/loans")
        .then()
                .statusCode(201)
                .body("loanReference", equalTo(loanReference))
                .extract()
                .path("id");

        assertThat(UUID.fromString(replayId)).isEqualTo(loanId);

        Map<String, Object> excessiveReq = Map.of(
                "customerId", customerId,
                "productId", productId,
                "principalAmount", 90000.00,
                "consolidatedBilling", false
        );

        given()
                .contentType(ContentType.JSON)
                .body(excessiveReq)
        .when()
                .post("/api/v1/loans")
        .then()
                .statusCode(422)
                .body("title", equalTo("INSUFFICIENT_CREDIT_LIMIT"));
    }

    @Test
    @Order(4)
    @DisplayName("4. Should asynchronously update customer utilized limit and dispatch SMS notification")
    void shouldSyncUtilizedLimitAndSendDisbursementNotification() {
        await().atMost(Duration.ofSeconds(15))
                .pollInterval(Duration.ofMillis(500))
                .untilAsserted(() -> {
                    given()
                    .when()
                        .get("/api/v1/customers/{customerId}", customerId)
                    .then()
                        .statusCode(200)
                        .body("loanLimit.utilizedLimit", comparesEqualTo(new BigDecimal("40000.00")))
                        .body("loanLimit.availableLimit", comparesEqualTo(new BigDecimal("60000.00")));

                    given()
                    .when()
                        .get("/api/v1/notifications/customer/{customerId}", customerId)
                    .then()
                        .statusCode(200)
                        .body("size()", greaterThanOrEqualTo(1))
                        .body("[0].loanId", equalTo(loanId.toString()))
                        .body("[0].status", equalTo("SENT"));
                });
    }

    @Test
    @Order(5)
    @DisplayName("5. Should settle loan via waterfall repayment and release customer limit asynchronously")
    void shouldRepayLoanAndReleaseCreditLimit() {
        Map<String, Object> repaymentReq = Map.of(
                "amount", totalRepayable,
                "paymentReference", "MPESA-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase(),
                "currency", "KES"
        );

        given()
                .contentType(ContentType.JSON)
                .body(repaymentReq)
        .when()
                .post("/api/v1/loans/{loanId}/repayments", loanId)
        .then()
                .statusCode(200)
                .body("status", equalTo("CLOSED"))
                .body("outstandingBalance", comparesEqualTo(BigDecimal.ZERO))
                .body("installments.status", everyItem(equalTo("PAID")));

        await().atMost(Duration.ofSeconds(15))
                .pollInterval(Duration.ofMillis(500))
                .untilAsserted(() -> {
                    given()
                    .when()
                            .get("/api/v1/customers/{customerId}", customerId)
                    .then()
                        .statusCode(200)
                        .body("loanLimit.utilizedLimit", comparesEqualTo(BigDecimal.ZERO))
                        .body("loanLimit.availableLimit", comparesEqualTo(new BigDecimal("100000.00")));

                    given()
                    .when()
                            .get("/api/v1/notifications/customer/{customerId}", customerId)
                    .then()
                            .statusCode(200)
                            .body("size()", greaterThanOrEqualTo(2));
                });
    }
}
