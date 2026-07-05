package com.aislate.identity.application.fake;

import com.aislate.identity.application.port.out.TokenIssuerPort;
import com.aislate.identity.domain.model.User;

/** Fake issuer producing predictable access tokens. */
public class FakeTokenIssuer implements TokenIssuerPort {

    public static final long TTL_SECONDS = 900;

    @Override
    public IssuedAccessToken issueFor(User user) {
        return new IssuedAccessToken("access-token-" + user.id(), TTL_SECONDS);
    }
}
