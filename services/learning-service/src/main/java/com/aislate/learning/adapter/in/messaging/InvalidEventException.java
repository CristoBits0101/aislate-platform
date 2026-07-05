package com.aislate.learning.adapter.in.messaging;

/** A consumed record that does not match the event envelope contract. */
public class InvalidEventException extends RuntimeException {

    public InvalidEventException(String message, Throwable cause) {
        super(message, cause);
    }
}
