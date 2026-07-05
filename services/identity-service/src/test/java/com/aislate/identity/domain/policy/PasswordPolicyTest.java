package com.aislate.identity.domain.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.aislate.identity.domain.exception.WeakPasswordException;

class PasswordPolicyTest {

    private final PasswordPolicy policy = CompositePasswordPolicy.defaultPolicy();

    @Test
    void acceptsCompliantPassword() {
        assertThat(policy.violationsOf("Str0ngPass")).isEmpty();
    }

    @Test
    void aggregatesViolationsFromEveryRule() {
        assertThat(policy.violationsOf("abc")).hasSize(3);
    }

    @Test
    void rejectsPasswordWithoutDigit() {
        assertThat(policy.violationsOf("NoDigitsHere"))
                .containsExactly("must contain a digit");
    }

    @Test
    void ensureCompliantThrowsWithViolationDetails() {
        assertThatThrownBy(() -> policy.ensureCompliant("short"))
                .isInstanceOf(WeakPasswordException.class)
                .extracting(e -> ((WeakPasswordException) e).violations())
                .satisfies(violations -> assertThat((Iterable<?>) violations).isNotEmpty());
    }
}
