package com.aislate.identity.config;

import java.time.Duration;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.aislate.identity.application.port.out.ClockPort;
import com.aislate.identity.application.port.out.RefreshTokenStorePort;
import com.aislate.identity.application.port.out.TokenIssuerPort;
import com.aislate.identity.application.service.TokenPairFactory;
import com.aislate.identity.domain.policy.CompositePasswordPolicy;
import com.aislate.identity.domain.policy.PasswordPolicy;

/**
 * Wires framework-free application and domain collaborators as beans.
 *
 * <p>Keeping this wiring here lets {@link TokenPairFactory} and the password
 * policy stay free of Spring annotations.</p>
 */
@Configuration
public class ApplicationConfig {

    @Bean
    ClockPort clockPort() {
        return Instant::now;
    }

    @Bean
    PasswordPolicy passwordPolicy() {
        return CompositePasswordPolicy.defaultPolicy();
    }

    @Bean
    TokenPairFactory tokenPairFactory(
            TokenIssuerPort tokenIssuer,
            RefreshTokenStorePort refreshTokenStore,
            ClockPort clock,
            @Value("${identity.security.refresh-token-ttl-days:30}") long refreshTokenTtlDays) {
        return new TokenPairFactory(tokenIssuer, refreshTokenStore, clock, Duration.ofDays(refreshTokenTtlDays));
    }
}
