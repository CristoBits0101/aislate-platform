package com.aislate.identity.domain.exception;

/** Base class for all business-rule violations raised by the domain layer. */
public abstract class DomainException extends RuntimeException {

    protected DomainException(String message) {
        super(message);
    }
}
