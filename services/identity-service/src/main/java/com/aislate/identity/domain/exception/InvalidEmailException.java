package com.aislate.identity.domain.exception;

/** Raised when a value cannot be parsed into a valid email address. */
public class InvalidEmailException extends DomainException {

    public InvalidEmailException(String value) {
        super("Invalid email address: " + (value == null ? "<null>" : value));
    }
}
