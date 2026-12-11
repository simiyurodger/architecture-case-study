package com.lending.product;

import com.lending.data.enums.DomainEnums.CalculationType;
import com.lending.data.enums.DomainEnums.FeeTiming;
import com.lending.data.enums.DomainEnums.FeeType;
import com.lending.data.enums.DomainEnums.LoanStructure;
import com.lending.data.enums.DomainEnums.TenureUnit;
import com.lending.product.dto.CreateProductRequest;
import com.lending.product.dto.LoanProductResponse;
import com.lending.product.dto.ProductFeeRequest;
import com.lending.product.service.ProductCommandService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.locations=classpath:db/migration",
        "spring.cache.type=none"
})
@Import(ProductServiceIntegrationTest.TestCacheConfig.class)
@Testcontainers
class ProductServiceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @TestConfiguration(proxyBeanMethods = false)
    static class TestCacheConfig {
        @Bean
        @Primary
        CacheManager testCacheManager() {
            return new ConcurrentMapCacheManager();
        }
    }

    @Autowired
    private ProductCommandService productCommandService;

    @Test
    void createsProductWithFeeAndTogglesStatus() {
        String code = "TEST-" + UUID.randomUUID();
        ProductFeeRequest fee = new ProductFeeRequest(
                FeeType.SERVICE_FEE,
                CalculationType.PERCENTAGE,
                new BigDecimal("5.0000"),
                FeeTiming.ORIGINATION,
                0
        );
        CreateProductRequest request = new CreateProductRequest(
                code,
                "Test Product",
                "Integration test product",
                "KES",
                new BigDecimal("5000.0000"),
                new BigDecimal("50000.0000"),
                30,
                TenureUnit.DAYS,
                LoanStructure.INSTALLMENTS,
                2,
                3,
                90,
                List.of(fee)
        );

        LoanProductResponse created = productCommandService.createProduct(request);
        LoanProductResponse inactive = productCommandService.setProductActiveStatus(created.id(), false);

        assertThat(created.code()).isEqualTo(code.toUpperCase());
        assertThat(created.fees()).hasSize(1);
        assertThat(inactive.active()).isFalse();
    }
}
