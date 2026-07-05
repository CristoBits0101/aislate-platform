package com.aislate.gateway.ratelimit;

import java.net.InetSocketAddress;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.support.ipresolver.XForwardedRemoteAddressResolver;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

/**
 * Rate-limit bucketing key: the JWT {@code sub} claim when the caller is
 * authenticated, otherwise the client IP.
 *
 * <p>Keying on the user (not the IP) for authenticated traffic means one noisy
 * user cannot exhaust the budget of everyone behind the same NAT, and cannot
 * dodge the limit by hopping networks. The IP fallback still protects the
 * public endpoints (login, token refresh) against brute force.
 *
 * <p>The IP is taken from {@code X-Forwarded-For} with a trusted depth of 1,
 * i.e. the address set by the single load balancer in front of the gateway;
 * deeper entries are client-controlled and must not be trusted.
 */
@Component
public class PrincipalOrIpKeyResolver implements KeyResolver {

    static final String UNKNOWN_KEY = "unknown";

    private final XForwardedRemoteAddressResolver remoteAddressResolver =
            XForwardedRemoteAddressResolver.maxTrustedIndex(1);

    @Override
    public Mono<String> resolve(ServerWebExchange exchange) {
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .flatMap(this::subjectOf)
                .switchIfEmpty(Mono.fromSupplier(() -> clientIp(exchange)));
    }

    private Mono<String> subjectOf(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken jwt) {
            String subject = jwt.getToken().getSubject();
            if (subject != null && !subject.isBlank()) {
                return Mono.just(subject);
            }
        }
        return Mono.empty();
    }

    private String clientIp(ServerWebExchange exchange) {
        InetSocketAddress address = remoteAddressResolver.resolve(exchange);
        if (address == null || address.getAddress() == null) {
            return UNKNOWN_KEY;
        }
        return address.getAddress().getHostAddress();
    }
}
