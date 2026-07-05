package com.aislate.identity.domain.policy;

import java.util.List;

import com.aislate.identity.domain.exception.WeakPasswordException;

/**
 * Strategy for validating raw passwords before they are hashed.
 *
 * <p>Implementations are small composable rules; see
 * {@link CompositePasswordPolicy} for the aggregation strategy.</p>
 */
public interface PasswordPolicy {

    /**
     * Returns human-readable violations, or an empty list when compliant.
     */
    List<String> violationsOf(String rawPassword);

    /**
     * Convenience guard that throws when the password is not compliant.
     *
     * @throws WeakPasswordException listing every violated rule
     */
    default void ensureCompliant(String rawPassword) {
        List<String> violations = violationsOf(rawPassword);
        if (!violations.isEmpty()) {
            throw new WeakPasswordException(violations);
        }
    }
}
