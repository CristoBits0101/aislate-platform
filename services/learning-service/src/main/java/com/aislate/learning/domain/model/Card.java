package com.aislate.learning.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity inside the {@link Deck} aggregate: a flashcard with its current
 * SM-2 scheduling state.
 *
 * <p>Identity is the card id; {@code front}/{@code back} are fixed at
 * creation while the {@link ReviewState} evolves review after review by
 * replacing the immutable value object.</p>
 */
public final class Card {

    private final UUID id;
    private final String front;
    private final String back;
    private ReviewState reviewState;

    private Card(UUID id, String front, String back, ReviewState reviewState) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.front = requireText(front, "front");
        this.back = requireText(back, "back");
        this.reviewState = Objects.requireNonNull(reviewState, "reviewState must not be null");
    }

    /** Creates a brand-new card, immediately due for its first review. */
    static Card create(String front, String back, Instant now) {
        return new Card(UUID.randomUUID(), front, back, ReviewState.initial(now));
    }

    /** Rehydrates a card from persistence without invoking creation rules. */
    public static Card restore(UUID id, String front, String back, ReviewState reviewState) {
        return new Card(id, front, back, reviewState);
    }

    /** Replaces the scheduling state after a review. */
    void applyReview(ReviewState nextState) {
        this.reviewState = Objects.requireNonNull(nextState, "nextState must not be null");
    }

    public UUID id() {
        return id;
    }

    public String front() {
        return front;
    }

    public String back() {
        return back;
    }

    public ReviewState reviewState() {
        return reviewState;
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return trimmed;
    }
}
