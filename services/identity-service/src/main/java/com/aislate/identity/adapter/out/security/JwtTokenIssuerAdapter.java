package com.aislate.identity.adapter.out.security;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.aislate.identity.application.port.out.ClockPort;
import com.aislate.identity.application.port.out.TokenIssuerPort;
import com.aislate.identity.domain.model.User;

import io.jsonwebtoken.Jwts;

/**
 * RS256 JWT implementation of {@link TokenIssuerPort} based on jjwt.
 *
 * <p>Issues short-lived access tokens carrying {@code sub}, {@code email}
 * and {@code roles} claims plus the {@code kid} header so consumers can pick
 * the right key from the JWKS endpoint.</p>
 */
@Component
public class JwtTokenIssuerAdapter implements TokenIssuerPort {

    private final RsaKeyProvider keyProvider;
    private final ClockPort clock;
    private final String issuer;
    private final long accessTokenTtlSeconds;

    public JwtTokenIssuerAdapter(
            RsaKeyProvider keyProvider,
            ClockPort clock,
            @Value("${identity.security.jwt.issuer:identity-service}") String issuer,
            @Value("${identity.security.jwt.access-token-ttl-seconds:900}") long accessTokenTtlSeconds) {
        this.keyProvider = keyProvider;
        this.clock = clock;
        this.issuer = issuer;
        this.accessTokenTtlSeconds = accessTokenTtlSeconds;
    }

    @Override
    public IssuedAccessToken issueFor(User user) {
        Instant now = clock.now();
        Instant expiresAt = now.plusSeconds(accessTokenTtlSeconds);
        String token = Jwts.builder()
                .header().keyId(keyProvider.keyId()).and()
                .issuer(issuer)
                .subject(user.id().toString())
                .claim("email", user.email().value())
                .claim("roles", List.copyOf(user.roles()))
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(keyProvider.privateKey(), Jwts.SIG.RS256)
                .compact();
        return new IssuedAccessToken(token, accessTokenTtlSeconds);
    }
}
