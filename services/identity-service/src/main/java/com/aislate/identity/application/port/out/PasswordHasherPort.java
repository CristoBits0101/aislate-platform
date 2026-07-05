package com.aislate.identity.application.port.out;

import com.aislate.identity.domain.model.HashedPassword;

/** Outbound port abstracting the password hashing algorithm. */
public interface PasswordHasherPort {

    HashedPassword hash(String rawPassword);

    boolean matches(String rawPassword, HashedPassword hashedPassword);
}
