package com.aislate.identity.domain.policy;

import java.util.ArrayList;
import java.util.List;

/**
 * Composite that evaluates every configured rule and aggregates violations.
 *
 * <p>Strategy + Composite: the effective policy is assembled from small
 * single-purpose rules, so requirements can change without touching the
 * services that enforce them.</p>
 */
public final class CompositePasswordPolicy implements PasswordPolicy {

    private final List<PasswordPolicy> rules;

    public CompositePasswordPolicy(List<PasswordPolicy> rules) {
        if (rules == null || rules.isEmpty()) {
            throw new IllegalArgumentException("at least one rule is required");
        }
        this.rules = List.copyOf(rules);
    }

    /** Baseline policy: 8+ characters with upper, lower and digit. */
    public static CompositePasswordPolicy defaultPolicy() {
        return new CompositePasswordPolicy(List.of(
                new MinimumLengthRule(8),
                CharacterClassRule.uppercase(),
                CharacterClassRule.lowercase(),
                CharacterClassRule.digit()));
    }

    @Override
    public List<String> violationsOf(String rawPassword) {
        List<String> violations = new ArrayList<>();
        for (PasswordPolicy rule : rules) {
            violations.addAll(rule.violationsOf(rawPassword));
        }
        return List.copyOf(violations);
    }
}
