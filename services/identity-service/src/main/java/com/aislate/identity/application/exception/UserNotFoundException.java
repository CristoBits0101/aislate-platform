package com.aislate.identity.application.exception;

import java.util.UUID;

/** Raised when the requested user does not exist. */
public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException(UUID userId) {
        super("User not found: " + userId);
    }
}
