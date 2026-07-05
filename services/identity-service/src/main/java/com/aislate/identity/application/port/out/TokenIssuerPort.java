package com.aislate.identity.application.port.out;

import com.aislate.identity.domain.model.User;

/** Outbound port abstracting access token creation. */
public interface TokenIssuerPort {

    /** Issues a signed short-lived access token for the given user. */
    IssuedAccessToken issueFor(User user);

    /**
     * @param token            serialized signed token
     * @param expiresInSeconds time to live communicated to the client
     */
    record IssuedAccessToken(String token, long expiresInSeconds) {
    }
}
