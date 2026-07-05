package com.aislate.learning.domain.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Immutable value object holding the SM-2 scheduling state of a card.
 *
 * <p>The four components are exactly the variables of the SuperMemo-2
 * algorithm:</p>
 * <ul>
 *   <li>{@code easinessFactor} (EF) — how easy the card is; never below
 *       {@value #MINIMUM_EASINESS_FACTOR}, starts at
 *       {@value #INITIAL_EASINESS_FACTOR};</li>
 *   <li>{@code repetitions} — count of consecutive successful reviews
 *       (quality &gt;= 3); reset to zero on failure;</li>
 *   <li>{@code intervalDays} — days between the last review and
 *       {@code dueAt}; zero for a card that was never reviewed;</li>
 *   <li>{@code dueAt} — the moment the card becomes due again.</li>
 * </ul>
 *
 * <p>Being a value object, a review never mutates the state: the algorithm
 * derives a new {@code ReviewState} from the current one.</p>
 */
public record ReviewState(double easinessFactor, int repetitions, int intervalDays, Instant dueAt) {

    /** EF assigned to a brand-new card (SM-2 default). */
    public static final double INITIAL_EASINESS_FACTOR = 2.5;

    /** Hard floor for EF defined by SM-2; below it intervals collapse. */
    public static final double MINIMUM_EASINESS_FACTOR = 1.3;

    public ReviewState {
        Objects.requireNonNull(dueAt, "dueAt must not be null");
        if (easinessFactor < MINIMUM_EASINESS_FACTOR) {
            throw new IllegalArgumentException(
                    "easinessFactor must be >= " + MINIMUM_EASINESS_FACTOR + " but was " + easinessFactor);
        }
        if (repetitions < 0) {
            throw new IllegalArgumentException("repetitions must be >= 0 but was " + repetitions);
        }
        if (intervalDays < 0) {
            throw new IllegalArgumentException("intervalDays must be >= 0 but was " + intervalDays);
        }
    }

    /** State of a card that has never been reviewed: immediately due. */
    public static ReviewState initial(Instant now) {
        return new ReviewState(INITIAL_EASINESS_FACTOR, 0, 0, now);
    }
}
