package com.aislate.identity.domain.policy;

import java.util.List;

/** Rule requiring a minimum password length. */
public final class MinimumLengthRule implements PasswordPolicy {

    private final int minLength;

    public MinimumLengthRule(int minLength) {
        if (minLength < 1) {
            throw new IllegalArgumentException("minLength must be positive");
        }
        this.minLength = minLength;
    }

    @Override
    public List<String> violationsOf(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < minLength) {
            return List.of("must be at least " + minLength + " characters long");
        }
        return List.of();
    }
}
