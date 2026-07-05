package com.aislate.billing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Billing service entry point.
 *
 * <p>The service is split into two vertical slices (CQRS): the {@code command}
 * package owns the write side (Kafka consumers, the QuotaAccount aggregate and
 * the transactional outbox) and the {@code query} package owns the read side
 * (the usage_daily projection and the REST API).
 */
@SpringBootApplication
@EnableScheduling
public class BillingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(BillingServiceApplication.class, args);
    }
}
