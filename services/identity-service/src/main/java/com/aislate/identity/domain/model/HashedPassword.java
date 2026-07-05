package com.aislate.identity.domain.model;

/**
 * Value object holding an already-hashed password.
 *
 * <p>The domain never sees raw passwords. Hashing is performed by an
 * application-layer port so the aggregate only stores an opaque hash.</p>
 */
public record HashedPassword(String value) {

    public HashedPassword {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("hashed password must not be blank");
        }
    }

    public static HashedPassword of(String value) {
        return new HashedPassword(value);
    }

    /** Never expose the hash through logs or debuggers by accident. */
    @Override
    public String toString() {
        return "HashedPassword[REDACTED]";
    }
}
