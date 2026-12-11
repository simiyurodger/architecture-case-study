package com.lending.gateway.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Architecture Case Study Lending API",
                version = "1.0",
                description = "Customer, product, loan, and notification APIs"
        )
)
public class GatewayCrossCuttingConfig {
}
