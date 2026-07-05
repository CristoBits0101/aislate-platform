package com.aislate.learning.domain.scheduling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.aislate.learning.domain.exception.InvalidQualityException;
import com.aislate.learning.domain.model.ReviewState;

/**
 * Exhaustive table-driven specification of the SM-2 scheduler.
 *
 * <p>Each row is one transition of the algorithm's state machine:
 * (EF, repetitions, interval) x quality -&gt; (EF', repetitions', interval').</p>
 */
class Sm2AlgorithmTest {

    private static final Instant REVIEWED_AT = Instant.parse("2026-07-01T10:00:00Z");
    private static final double EF_DELTA = 1e-9;

    private final Sm2Algorithm algorithm = new Sm2Algorithm();

    @ParameterizedTest(name = "[{index}] EF={0} reps={1} interval={2}d + q={3} -> EF={4} reps={5} interval={6}d")
    @CsvSource({
            // --- failure (q < 3): repetitions reset, interval back to 1 day, EF untouched
            // currentEf, currentReps, currentInterval, quality, expectedEf, expectedReps, expectedInterval
            "2.5,  0,  0,   0,   2.5,  0,  1",
            "2.5,  1,  1,   1,   2.5,  0,  1",
            "2.36, 3, 15,   2,   2.36, 0,  1",
            "1.3,  5, 40,   0,   1.3,  0,  1",

            // --- first successful repetition: I(1) = 1 day
            "2.5,  0,  0,   3,   2.36, 1,  1",  // hard recall: EF drops by 0.14
            "2.5,  0,  0,   4,   2.5,  1,  1",  // hesitant: EF unchanged
            "2.5,  0,  0,   5,   2.6,  1,  1",  // perfect: EF rises by 0.1

            // --- second successful repetition: I(2) = 6 days
            "2.5,  1,  1,   4,   2.5,  2,  6",
            "2.6,  1,  1,   5,   2.7,  2,  6",

            // --- later repetitions: I(n) = round(I(n-1) * EF')
            "2.5,  2,  6,   4,   2.5,  3, 15",  // round(6 * 2.5)  = 15
            "2.5,  3, 15,   4,   2.5,  4, 38",  // round(15 * 2.5) = 38
            "2.5,  2,  6,   5,   2.6,  3, 16",  // round(6 * 2.6)  = 16 (EF' applies)
            "2.5,  2,  6,   3,   2.36, 3, 14",  // round(6 * 2.36) = 14

            // --- EF floor at 1.3: it never sinks below, intervals keep growing
            "1.3,  1,  1,   3,   1.3,  2,  6",  // 1.3 - 0.14 would be 1.16, clamped
            "1.4,  2,  6,   3,   1.3,  3,  8",  // 1.26 clamped to 1.3, round(6 * 1.3) = 8
            "1.3,  2,  6,   3,   1.3,  3,  8",
            "1.3,  3,  8,   5,   1.4,  4, 11",  // recovery: round(8 * 1.4) = 11
    })
    void transitionTable(
            double currentEf, int currentReps, int currentInterval, int quality,
            double expectedEf, int expectedReps, int expectedInterval) {
        ReviewState current = new ReviewState(currentEf, currentReps, currentInterval, REVIEWED_AT);

        ReviewState next = algorithm.next(current, quality, REVIEWED_AT);

        assertEquals(expectedEf, next.easinessFactor(), EF_DELTA, "easiness factor");
        assertEquals(expectedReps, next.repetitions(), "repetitions");
        assertEquals(expectedInterval, next.intervalDays(), "interval days");
        assertEquals(REVIEWED_AT.plus(expectedInterval, ChronoUnit.DAYS), next.dueAt(), "due date");
    }

    @Nested
    @DisplayName("interval sequence")
    class IntervalSequence {

        @Test
        @DisplayName("grows 1 -> 6 -> round(previous * EF) across consecutive successes")
        void classicSequenceFromAFreshCard() {
            ReviewState state = ReviewState.initial(REVIEWED_AT);

            state = algorithm.next(state, 4, REVIEWED_AT);
            assertEquals(1, state.intervalDays());

            state = algorithm.next(state, 4, state.dueAt());
            assertEquals(6, state.intervalDays());

            state = algorithm.next(state, 4, state.dueAt());
            assertEquals(15, state.intervalDays()); // round(6 * 2.5)

            state = algorithm.next(state, 4, state.dueAt());
            assertEquals(38, state.intervalDays()); // round(15 * 2.5)
        }

        @Test
        @DisplayName("a failure restarts the sequence at 1 day but keeps the learned EF")
        void failureRestartsSequence() {
            ReviewState mature = new ReviewState(2.7, 4, 38, REVIEWED_AT);

            ReviewState afterLapse = algorithm.next(mature, 1, REVIEWED_AT);

            assertEquals(0, afterLapse.repetitions());
            assertEquals(1, afterLapse.intervalDays());
            assertEquals(2.7, afterLapse.easinessFactor(), EF_DELTA);
            assertEquals(REVIEWED_AT.plus(1, ChronoUnit.DAYS), afterLapse.dueAt());
        }
    }

    @Nested
    @DisplayName("easiness factor dynamics")
    class EasinessFactorDynamics {

        @Test
        @DisplayName("quality 5 raises EF by 0.1")
        void perfectAnswerRaisesEf() {
            ReviewState next = algorithm.next(state(2.5), 5, REVIEWED_AT);
            assertTrue(next.easinessFactor() > 2.5);
            assertEquals(2.6, next.easinessFactor(), EF_DELTA);
        }

        @Test
        @DisplayName("quality 4 leaves EF unchanged")
        void hesitantAnswerKeepsEf() {
            ReviewState next = algorithm.next(state(2.5), 4, REVIEWED_AT);
            assertEquals(2.5, next.easinessFactor(), EF_DELTA);
        }

        @Test
        @DisplayName("quality 3 lowers EF by 0.14")
        void hardAnswerLowersEf() {
            ReviewState next = algorithm.next(state(2.5), 3, REVIEWED_AT);
            assertTrue(next.easinessFactor() < 2.5);
            assertEquals(2.36, next.easinessFactor(), EF_DELTA);
        }

        @Test
        @DisplayName("EF never sinks below the 1.3 floor no matter how many hard answers")
        void efNeverSinksBelowFloor() {
            ReviewState state = state(1.35);
            for (int i = 0; i < 10; i++) {
                state = algorithm.next(state, 3, REVIEWED_AT);
                assertTrue(state.easinessFactor() >= ReviewState.MINIMUM_EASINESS_FACTOR,
                        "EF must stay >= 1.3 but was " + state.easinessFactor());
            }
            assertEquals(ReviewState.MINIMUM_EASINESS_FACTOR, state.easinessFactor(), EF_DELTA);
        }

        private ReviewState state(double easinessFactor) {
            return new ReviewState(easinessFactor, 0, 0, REVIEWED_AT);
        }
    }

    @ParameterizedTest(name = "quality {0} is rejected")
    @ValueSource(ints = {-1, 6, 42, Integer.MIN_VALUE, Integer.MAX_VALUE})
    void qualityOutsideZeroToFiveIsRejected(int quality) {
        ReviewState state = ReviewState.initial(REVIEWED_AT);
        assertThrows(InvalidQualityException.class, () -> algorithm.next(state, quality, REVIEWED_AT));
    }

    @Test
    @DisplayName("the input state is never mutated (ReviewState is a value object)")
    void inputStateIsUntouched() {
        ReviewState current = new ReviewState(2.5, 2, 6, REVIEWED_AT);

        algorithm.next(current, 5, REVIEWED_AT);

        assertEquals(2.5, current.easinessFactor(), EF_DELTA);
        assertEquals(2, current.repetitions());
        assertEquals(6, current.intervalDays());
    }
}
