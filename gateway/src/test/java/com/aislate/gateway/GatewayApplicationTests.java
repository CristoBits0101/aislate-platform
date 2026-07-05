package com.aislate.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;

/**
 * Loads the full gateway configuration (routes, security, rate limiting,
 * circuit breaker). Redis and the identity service are connected lazily, so
 * no external infrastructure is required for the context to start.
 */
@SpringBootTest
class GatewayApplicationTests {

    @Autowired
    private RouteLocator routeLocator;

    @Test
    @DisplayName("application context loads with the full route and security configuration")
    void contextLoads() {
    }

    @Test
    @DisplayName("all four platform routes are registered")
    void routesAreConfigured() {
        List<Route> routes = routeLocator.getRoutes().collectList().block(Duration.ofSeconds(10));

        assertThat(routes).isNotNull();
        assertThat(routes).extracting(Route::getId)
                .contains("identity", "billing", "ai", "retrieval");
    }
}
