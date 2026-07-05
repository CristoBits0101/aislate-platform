package com.aislate.content;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Content service entry point.
 *
 * <p>The service is organized as Vertical Slices: each top-level package
 * ({@code templates}, {@code publications}, {@code socialposts}) is a
 * self-contained feature owning its controller, use-case handlers, JPA
 * entity, repository and DTOs. Slices never import each other; the only
 * shared code is the small {@code shared} kernel (content lifecycle state
 * machine, outbox, idempotent consumer, error contract).
 */
@SpringBootApplication
@EnableScheduling
public class ContentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ContentServiceApplication.class, args);
    }
}
