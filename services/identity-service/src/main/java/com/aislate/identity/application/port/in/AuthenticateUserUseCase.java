package com.aislate.identity.application.port.in;

/** Inbound port for password-based authentication. */
public interface AuthenticateUserUseCase {

    TokenPair authenticate(AuthenticateUserCommand command);

    record AuthenticateUserCommand(String email, String rawPassword) {
    }
}
