package com.aislate.billing.query.projection;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Composite key of the daily usage projection: one row per user and day. */
@Embeddable
public class UsageDailyId implements Serializable {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "day", nullable = false)
    private LocalDate day;

    protected UsageDailyId() {
        // for JPA
    }

    public UsageDailyId(UUID userId, LocalDate day) {
        this.userId = userId;
        this.day = day;
    }

    public UUID userId() {
        return userId;
    }

    public LocalDate day() {
        return day;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof UsageDailyId other)) {
            return false;
        }
        return Objects.equals(userId, other.userId) && Objects.equals(day, other.day);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, day);
    }
}
