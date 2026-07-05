package com.aislate.identity.application.exception;

/**
 * Raised on any failed login attempt.
 *
 * <p>The message is deliberately generic to prevent account enumeration.</p>
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid email or password");
    }
}
