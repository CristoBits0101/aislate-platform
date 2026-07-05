package com.aislate.identity.application.exception;

/** Raised when a refresh token is unknown, expired or already rotated. */
public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException() {
        super("Refresh token is invalid or expired");
    }
}
