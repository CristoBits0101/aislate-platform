package com.aislate.identity.application.fake;

import com.aislate.identity.application.port.out.PasswordHasherPort;
import com.aislate.identity.domain.model.HashedPassword;

/** Deterministic fake hasher, avoids BCrypt cost in unit tests. */
public class FakePasswordHasher implements PasswordHasherPort {

    private static final String PREFIX = "hashed:";

    @Override
    public HashedPassword hash(String rawPassword) {
        return HashedPassword.of(PREFIX + rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, HashedPassword hashedPassword) {
        return hashedPassword.value().equals(PREFIX + rawPassword);
    }
}
