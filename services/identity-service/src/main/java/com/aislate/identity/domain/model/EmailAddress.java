package com.aislate.identity.domain.model;

import java.util.Locale;
import java.util.regex.Pattern;

import com.aislate.identity.domain.exception.InvalidEmailException;

/**
 * Value object for a syntactically valid, normalized email address.
 *
 * <p>Validation happens in the compact constructor so an instance can never
 * exist in an invalid state. The value is trimmed and lower-cased, making
 * equality checks and unique constraints case-insensitive by construction.</p>
 */
public record EmailAddress(String value) {

    private static final Pattern VALID_EMAIL =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$");

    private static final int MAX_LENGTH = 320;

    public EmailAddress {
        if (value == null || value.isBlank()) {
            throw new InvalidEmailException(value);
        }
        value = value.trim().toLowerCase(Locale.ROOT);
        if (value.length() > MAX_LENGTH || !VALID_EMAIL.matcher(value).matches()) {
            throw new InvalidEmailException(value);
        }
    }

    public static EmailAddress of(String raw) {
        return new EmailAddress(raw);
    }

    @Override
    public String toString() {
        return value;
    }
}
