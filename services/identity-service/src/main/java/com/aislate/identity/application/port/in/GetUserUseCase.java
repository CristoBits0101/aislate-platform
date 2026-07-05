package com.aislate.identity.application.port.in;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** Inbound port for reading a user profile. */
public interface GetUserUseCase {

    UserView getById(UUID userId);

    /** Read model returned to driving adapters. */
    record UserView(
            UUID userId,
            String email,
            String status,
            Set<String> roles,
            Instant registeredAt) {
    }
}
