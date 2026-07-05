package com.aislate.learning.config;

import java.time.Instant;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.aislate.learning.application.port.out.ClockPort;
import com.aislate.learning.domain.scheduling.Sm2Algorithm;

/**
 * Wires framework-free domain and application collaborators as beans.
 *
 * <p><b>Security note:</b> this service deliberately has no authentication
 * layer of its own. It sits behind the API gateway, which validates the JWT
 * and forwards the authenticated subject in the {@code X-User-Id} header;
 * the service is not exposed outside the internal network. Keeping trust at
 * the edge avoids re-validating tokens in every service.</p>
 */
@Configuration
public class ApplicationConfig {

    @Bean
    ClockPort clockPort() {
        return Instant::now;
    }

    /** The SM-2 scheduler is pure domain logic, instantiated once and shared. */
    @Bean
    Sm2Algorithm sm2Algorithm() {
        return new Sm2Algorithm();
    }
}
