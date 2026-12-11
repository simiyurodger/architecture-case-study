package com.lending.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.data.redis.host=localhost",
        "spring.data.redis.port=6379"
})
class RouteConfigurationTest {

    @Autowired
    private RouteDefinitionLocator routeDefinitionLocator;

    @Test
    void exposesAllDownstreamRoutes() {
        List<String> ids = routeDefinitionLocator.getRouteDefinitions()
                .collectList()
                .block()
                .stream()
                .map(RouteDefinition::getId)
                .toList();

        assertThat(ids).contains(
                "customer-service-route",
                "product-service-route",
                "loan-service-route",
                "notification-service-route"
        );
    }
}
