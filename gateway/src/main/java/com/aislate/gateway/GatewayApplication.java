package com.aislate.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Edge gateway: the single public entry point of the platform.
 *
 * <p>Responsibilities: routing, JWT validation, per-user rate limiting,
 * timeouts, retries and circuit breaking. Business logic lives in the
 * downstream services.
 */
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
