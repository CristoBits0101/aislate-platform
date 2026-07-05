package com.aislate.identity.application.port.in;

/**
 * Inbound port for rotating a refresh token.
 *
 * <p>Rotation is single-use: the presented token is revoked and a fresh pair
 * is issued, which limits the blast radius of a leaked token.</p>
 */
public interface RefreshTokenUseCase {

    TokenPair refresh(RefreshTokenCommand command);

    record RefreshTokenCommand(String refreshToken) {
    }
}
