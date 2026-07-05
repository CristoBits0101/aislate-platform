package com.aislate.identity.domain.exception;

import com.aislate.identity.domain.model.UserId;

/** Raised when deletion is requested for a user already pending deletion. */
public class UserAlreadyDeletedException extends DomainException {

    public UserAlreadyDeletedException(UserId userId) {
        super("User " + userId + " is already pending deletion");
    }
}
