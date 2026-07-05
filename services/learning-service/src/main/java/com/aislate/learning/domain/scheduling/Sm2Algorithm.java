package com.aislate.learning.domain.scheduling;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import com.aislate.learning.domain.exception.InvalidQualityException;
import com.aislate.learning.domain.model.ReviewState;

/**
 * Faithful implementation of the SuperMemo-2 (SM-2) spaced-repetition
 * algorithm (P. A. Wozniak, 1987).
 *
 * <p>Given the current {@link ReviewState} of a card and the quality of the
 * learner's response, it computes the next state. Quality is graded on the
 * original 0-5 scale:</p>
 *
 * <pre>
 *   5 - perfect response
 *   4 - correct response after a hesitation
 *   3 - correct response recalled with serious difficulty
 *   2 - incorrect response; where the correct one seemed easy to recall
 *   1 - incorrect response; the correct one remembered
 *   0 - complete blackout
 * </pre>
 *
 * <h2>The algorithm</h2>
 *
 * <p><b>Failure (quality &lt; 3).</b> Repetitions restart from scratch:
 * {@code repetitions = 0}, {@code interval = 1 day}. Per the original
 * specification the easiness factor is left unchanged ("start repetitions
 * for the item from the beginning <i>without changing the E-Factor</i>").</p>
 *
 * <p><b>Success (quality &gt;= 3).</b> First the easiness factor is updated:</p>
 *
 * <pre>
 *   EF' = EF + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))
 * </pre>
 *
 * <p>so a perfect answer (q = 5) raises EF by 0.1, a hesitant one (q = 4)
 * leaves it unchanged, and a hard recall (q = 3) lowers it by 0.14. EF is
 * clamped to a floor of {@value ReviewState#MINIMUM_EASINESS_FACTOR} so the
 * interval progression never degenerates. Then the inter-repetition interval
 * grows as:</p>
 *
 * <pre>
 *   I(1) = 1 day
 *   I(2) = 6 days
 *   I(n) = round(I(n-1) * EF')   for n &gt; 2
 * </pre>
 *
 * <p>The next due date is {@code reviewedAt + interval}.</p>
 *
 * <p>This class is pure domain logic: deterministic, side-effect free and
 * dependency free, which is what makes it exhaustively table-testable.</p>
 */
public final class Sm2Algorithm {

    public static final int MIN_QUALITY = 0;
    public static final int MAX_QUALITY = 5;

    /** Quality below this threshold is a failed recall and resets repetitions. */
    public static final int SUCCESS_THRESHOLD = 3;

    private static final int FIRST_INTERVAL_DAYS = 1;
    private static final int SECOND_INTERVAL_DAYS = 6;

    /**
     * Computes the review state that follows {@code current} after a review
     * with the given quality at {@code reviewedAt}.
     *
     * @param current    the card's scheduling state before this review
     * @param quality    response quality on the 0-5 SM-2 scale
     * @param reviewedAt the moment the review happened
     * @return the next immutable state, never {@code null}
     * @throws InvalidQualityException if quality is outside [0, 5]
     */
    public ReviewState next(ReviewState current, int quality, Instant reviewedAt) {
        Objects.requireNonNull(current, "current state must not be null");
        Objects.requireNonNull(reviewedAt, "reviewedAt must not be null");
        if (quality < MIN_QUALITY || quality > MAX_QUALITY) {
            throw new InvalidQualityException(quality);
        }

        if (quality < SUCCESS_THRESHOLD) {
            // Failed recall: restart the repetition sequence, keep EF as-is.
            return new ReviewState(
                    current.easinessFactor(),
                    0,
                    FIRST_INTERVAL_DAYS,
                    reviewedAt.plus(FIRST_INTERVAL_DAYS, ChronoUnit.DAYS));
        }

        double nextEasiness = nextEasinessFactor(current.easinessFactor(), quality);
        int nextRepetitions = current.repetitions() + 1;
        int nextInterval = nextIntervalDays(nextRepetitions, current.intervalDays(), nextEasiness);

        return new ReviewState(
                nextEasiness,
                nextRepetitions,
                nextInterval,
                reviewedAt.plus(nextInterval, ChronoUnit.DAYS));
    }

    /** EF' = EF + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)), floored at 1.3. */
    private double nextEasinessFactor(double easinessFactor, int quality) {
        int miss = MAX_QUALITY - quality;
        double updated = easinessFactor + (0.1 - miss * (0.08 + miss * 0.02));
        return Math.max(ReviewState.MINIMUM_EASINESS_FACTOR, updated);
    }

    /** I(1) = 1, I(2) = 6, I(n) = round(I(n-1) * EF') for n &gt; 2. */
    private int nextIntervalDays(int repetitions, int previousIntervalDays, double easinessFactor) {
        if (repetitions == 1) {
            return FIRST_INTERVAL_DAYS;
        }
        if (repetitions == 2) {
            return SECOND_INTERVAL_DAYS;
        }
        return (int) Math.round(previousIntervalDays * easinessFactor);
    }
}
