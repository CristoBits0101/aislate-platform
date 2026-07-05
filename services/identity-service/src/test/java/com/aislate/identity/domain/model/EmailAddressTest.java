package com.aislate.identity.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.aislate.identity.domain.exception.InvalidEmailException;

class EmailAddressTest {

    @Test
    void acceptsValidEmail() {
        assertThat(EmailAddress.of("jane.doe@example.com").value())
                .isEqualTo("jane.doe@example.com");
    }

    @Test
    void normalizesToLowercaseAndTrims() {
        assertThat(EmailAddress.of("  Jane.DOE@Example.COM ").value())
                .isEqualTo("jane.doe@example.com");
    }

    @Test
    void equalityIsCaseInsensitiveByConstruction() {
        assertThat(EmailAddress.of("JANE@example.com"))
                .isEqualTo(EmailAddress.of("jane@example.com"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "not-an-email",
            "missing-at.example.com",
            "@example.com",
            "jane@",
            "jane@localhost",
            "jane doe@example.com"
    })
    void rejectsInvalidValues(String invalid) {
        assertThatThrownBy(() -> EmailAddress.of(invalid))
                .isInstanceOf(InvalidEmailException.class);
    }
}
