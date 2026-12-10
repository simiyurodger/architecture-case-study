package com.lending.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;

import java.util.Objects;

@Configuration
public class RateLimiterConfig {

    @Bean
    public KeyResolver clientKeyResolver() {
        return exchange -> {
            String clientHeader = exchange.getRequest().getHeaders().getFirst("X-Api-Client");
            if (clientHeader != null && !clientHeader.isBlank()) {
                return Mono.just(clientHeader);
            }
            String remoteAddr = Objects.requireNonNullElse(
                    exchange.getRequest().getRemoteAddress() != null
                            ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                            : null,
                    "anonymous"
            );
            return Mono.just(remoteAddr);
        };
    }
}
