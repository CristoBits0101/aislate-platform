package com.aislate.identity.domain.exception;

/** Raised when registering with an email that already belongs to an account. */
public class EmailAlreadyRegisteredException extends DomainException {

    public EmailAlreadyRegisteredException(String email) {
        super("Email is already registered: " + email);
    }
}
