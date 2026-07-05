package com.aislate.identity.application.port.in;

import java.time.Instant;
import java.util.UUID;

/** Inbound port for registering a new user account. */
public interface RegisterUserUseCase {

    RegisterUserResult register(RegisterUserCommand command);

    /** Registration request data as received from the driving adapter. */
    record RegisterUserCommand(String email, String rawPassword) {
    }

    /** Snapshot of the newly created account. */
    record RegisterUserResult(UUID userId, String email, String status, Instant registeredAt) {
    }
}
