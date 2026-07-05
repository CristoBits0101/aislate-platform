package com.aislate.gateway.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

/**
 * Edge security policy.
 *
 * <ul>
 *   <li>The gateway is an OAuth2 resource server: it validates JWT access
 *       tokens against the identity service JWKS endpoint and rejects
 *       unauthenticated traffic before it reaches any downstream service.</li>
 *   <li>{@code /api/auth/**} and {@code /.well-known/**} are public: they are
 *       exactly the endpoints needed to obtain and verify tokens.</li>
 *   <li>The validated {@code Authorization: Bearer} header is propagated
 *       unchanged to downstream services, which can re-verify it statelessly
 *       against the same JWKS (defense in depth, zero shared session state).</li>
 * </ul>
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                // Stateless bearer-token API: CSRF does not apply.
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(Customizer.withDefaults())
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers("/api/auth/**", "/.well-known/**").permitAll()
                        .pathMatchers("/fallback/**").permitAll()
                        .pathMatchers("/actuator/health/**", "/actuator/health").permitAll()
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .build();
    }

    /**
     * CORS for the Next.js frontend. Defined here (not only in gateway route
     * config) so Spring Security answers preflight requests before the
     * authorization rules would reject the unauthenticated OPTIONS call.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:3000"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setExposedHeaders(List.of("X-RateLimit-Remaining", "X-RateLimit-Burst-Capacity", "X-RateLimit-Replenish-Rate"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
