package com.aislate.identity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point of the identity-service microservice.
 *
 * <p>Scheduling is enabled globally to drive the transactional outbox
 * polling relay. The relay bean itself can be switched off with the
 * {@code identity.outbox.relay.enabled} property (it is off in tests).</p>
 */
@SpringBootApplication
@EnableScheduling
public class IdentityServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(IdentityServiceApplication.class, args);
    }
}
