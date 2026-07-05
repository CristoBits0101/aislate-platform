package com.aislate.gateway.ratelimit;

import java.net.InetSocketAddress;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import reactor.test.StepVerifier;

class PrincipalOrIpKeyResolverTest {

    private final PrincipalOrIpKeyResolver resolver = new PrincipalOrIpKeyResolver();

    @Test
    @DisplayName("authenticated requests are keyed by the JWT sub claim")
    void keysAuthenticatedRequestsByJwtSubject() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/ai/chat")
                        .remoteAddress(new InetSocketAddress("10.0.0.7", 51234))
                        .build());

        StepVerifier.create(resolver.resolve(exchange)
                        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(jwtAuth("user-42"))))
                .expectNext("user-42")
                .verifyComplete();
    }

    @Test
    @DisplayName("anonymous requests fall back to the client IP")
    void keysAnonymousRequestsByIp() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/auth/login")
                        .remoteAddress(new InetSocketAddress("10.0.0.7", 51234))
                        .build());

        StepVerifier.create(resolver.resolve(exchange))
                .expectNext("10.0.0.7")
                .verifyComplete();
    }

    @Test
    @DisplayName("the address forwarded by the trusted load balancer wins over the socket address")
    void honorsTrustedXForwardedFor() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/auth/login")
                        .header("X-Forwarded-For", "203.0.113.9")
                        .remoteAddress(new InetSocketAddress("10.0.0.7", 51234))
                        .build());

        StepVerifier.create(resolver.resolve(exchange))
                .expectNext("203.0.113.9")
                .verifyComplete();
    }

    @Test
    @DisplayName("a request with no resolvable address maps to the shared unknown bucket")
    void fallsBackToUnknownKey() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/auth/login").build());

        StepVerifier.create(resolver.resolve(exchange))
                .expectNext(PrincipalOrIpKeyResolver.UNKNOWN_KEY)
                .verifyComplete();
    }

    private static JwtAuthenticationToken jwtAuth(String subject) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(subject)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
        return new JwtAuthenticationToken(jwt);
    }
}
