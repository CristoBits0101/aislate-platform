package com.aislate.learning.domain.exception;

/** Base class for all learning domain rule violations. */
public abstract class DomainException extends RuntimeException {

    protected DomainException(String message) {
        super(message);
    }
}
