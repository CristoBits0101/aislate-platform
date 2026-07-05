package com.aislate.identity.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Value object identifying a {@link User} aggregate.
 *
 * <p>Wrapping the raw {@link UUID} gives the identifier a type of its own,
 * which prevents accidental mix-ups with other UUID-based identifiers.</p>
 */
public record UserId(UUID value) {

    public UserId {
        Objects.requireNonNull(value, "user id must not be null");
    }

    /** Generates a brand new random identifier. */
    public static UserId newId() {
        return new UserId(UUID.randomUUID());
    }

    /** Parses the textual UUID representation. */
    public static UserId fromString(String raw) {
        return new UserId(UUID.fromString(raw));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
