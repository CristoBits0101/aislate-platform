package com.aislate.content.shared;

/**
 * Thrown by {@link ContentStatus} when an action is not legal in the current
 * lifecycle state. Mapped to a 409 Conflict Problem Details response: the
 * request was well-formed but conflicts with the current state of the
 * resource.
 */
public class InvalidTransitionException extends RuntimeException {

    private final ContentStatus currentStatus;
    private final String action;

    public InvalidTransitionException(ContentStatus currentStatus, String action, String reason) {
        super("Cannot %s content in status %s: %s".formatted(action, currentStatus, reason));
        this.currentStatus = currentStatus;
        this.action = action;
    }

    public ContentStatus currentStatus() {
        return currentStatus;
    }

    public String action() {
        return action;
    }
}
