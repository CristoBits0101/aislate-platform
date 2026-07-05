package com.aislate.billing.common;

/**
 * Raised when an incoming Kafka record cannot be parsed or violates the
 * envelope contract. Listeners treat it as a poison pill: log and skip,
 * because redelivering a malformed record can never succeed.
 */
public class InvalidEventException extends RuntimeException {

    public InvalidEventException(String message) {
        super(message);
    }

    public InvalidEventException(String message, Throwable cause) {
        super(message, cause);
    }
}
