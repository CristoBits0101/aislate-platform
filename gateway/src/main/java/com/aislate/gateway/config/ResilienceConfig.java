package com.aislate.gateway.config;

import java.time.Duration;

import org.springframework.cloud.circuitbreaker.resilience4j.ReactiveResilience4JCircuitBreakerFactory;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;

/**
 * Circuit breaker tuning for the AI route.
 *
 * <p>LLM calls are slow and expensive; when the AI service degrades, failing
 * fast at the edge protects gateway worker threads and gives clients an
 * immediate, well-formed 503 instead of piling up timeouts. Streaming
 * responses can legitimately take tens of seconds, hence the generous time
 * limiter.
 */
@Configuration
public class ResilienceConfig {

    public static final String AI_CIRCUIT_BREAKER = "ai";

    @Bean
    public Customizer<ReactiveResilience4JCircuitBreakerFactory> aiCircuitBreakerCustomizer() {
        return factory -> factory.configure(builder -> builder
                        .circuitBreakerConfig(CircuitBreakerConfig.custom()
                                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                                .slidingWindowSize(20)
                                .minimumNumberOfCalls(10)
                                .failureRateThreshold(50.0f)
                                .waitDurationInOpenState(Duration.ofSeconds(10))
                                .permittedNumberOfCallsInHalfOpenState(3)
                                .build())
                        .timeLimiterConfig(TimeLimiterConfig.custom()
                                .timeoutDuration(Duration.ofSeconds(30))
                                .build()),
                AI_CIRCUIT_BREAKER);
    }
}
