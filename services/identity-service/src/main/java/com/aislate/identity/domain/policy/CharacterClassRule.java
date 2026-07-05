package com.aislate.identity.domain.policy;

import java.util.List;
import java.util.function.IntPredicate;

/**
 * Rule requiring at least one character of a given class.
 *
 * <p>Factory methods cover the common classes so callers compose policies
 * declaratively, e.g. {@code CharacterClassRule.digit()}.</p>
 */
public final class CharacterClassRule implements PasswordPolicy {

    private final IntPredicate predicate;
    private final String violationMessage;

    private CharacterClassRule(IntPredicate predicate, String violationMessage) {
        this.predicate = predicate;
        this.violationMessage = violationMessage;
    }

    public static CharacterClassRule uppercase() {
        return new CharacterClassRule(Character::isUpperCase, "must contain an uppercase letter");
    }

    public static CharacterClassRule lowercase() {
        return new CharacterClassRule(Character::isLowerCase, "must contain a lowercase letter");
    }

    public static CharacterClassRule digit() {
        return new CharacterClassRule(Character::isDigit, "must contain a digit");
    }

    @Override
    public List<String> violationsOf(String rawPassword) {
        if (rawPassword == null || rawPassword.chars().noneMatch(predicate)) {
            return List.of(violationMessage);
        }
        return List.of();
    }
}
