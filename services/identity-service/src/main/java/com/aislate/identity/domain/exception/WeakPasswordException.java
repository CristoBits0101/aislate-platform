package com.aislate.identity.domain.exception;

import java.util.List;

/** Raised when a raw password does not satisfy the active password policy. */
public class WeakPasswordException extends DomainException {

    private final List<String> violations;

    public WeakPasswordException(List<String> violations) {
        super("Password does not meet the policy: " + String.join("; ", violations));
        this.violations = List.copyOf(violations);
    }

    public List<String> violations() {
        return violations;
    }
}
