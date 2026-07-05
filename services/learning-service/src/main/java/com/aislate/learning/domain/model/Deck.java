package com.aislate.learning.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.aislate.learning.domain.exception.CardNotFoundException;
import com.aislate.learning.domain.exception.DeckFullException;
import com.aislate.learning.domain.exception.DuplicateCardException;
import com.aislate.learning.domain.scheduling.Sm2Algorithm;

/**
 * Aggregate root: a user's deck of flashcards.
 *
 * <p>Invariants enforced here, on every mutation path:</p>
 * <ul>
 *   <li>a deck holds at most {@value #MAX_CARDS} cards;</li>
 *   <li>no two cards may share the same front text (compared trimmed and
 *       case-insensitively).</li>
 * </ul>
 *
 * <p>Pure domain object: no Spring, no JPA, no I/O.</p>
 */
public final class Deck {

    /** Maximum number of cards a single deck may contain. */
    public static final int MAX_CARDS = 1000;

    private final UUID id;
    private final UUID userId;
    private final String name;
    private final List<Card> cards;

    private Deck(UUID id, UUID userId, String name, List<Card> cards) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.name = requireText(name);
        this.cards = new ArrayList<>(cards);
    }

    /** Creates a new empty deck owned by {@code userId}. */
    public static Deck create(UUID userId, String name) {
        return new Deck(UUID.randomUUID(), userId, name, List.of());
    }

    /** Rehydrates a deck from persistence without invoking creation rules. */
    public static Deck restore(UUID id, UUID userId, String name, List<Card> cards) {
        return new Deck(id, userId, name, cards);
    }

    /**
     * Adds a new card, immediately due for its first review.
     *
     * @throws DeckFullException      if the deck already holds {@value #MAX_CARDS} cards
     * @throws DuplicateCardException if a card with the same front text exists
     */
    public Card addCard(String front, String back, Instant now) {
        if (cards.size() >= MAX_CARDS) {
            throw new DeckFullException(id, MAX_CARDS);
        }
        Card card = Card.create(front, back, now);
        if (containsFront(card.front())) {
            throw new DuplicateCardException(id, card.front());
        }
        cards.add(card);
        return card;
    }

    /**
     * Reviews a card: delegates the scheduling math to {@link Sm2Algorithm}
     * and replaces the card's state with the computed one.
     *
     * @return the card with its updated {@link ReviewState}
     * @throws CardNotFoundException if the card does not belong to this deck
     */
    public Card reviewCard(UUID cardId, int quality, Instant reviewedAt, Sm2Algorithm algorithm) {
        Objects.requireNonNull(algorithm, "algorithm must not be null");
        Card card = cardById(cardId);
        card.applyReview(algorithm.next(card.reviewState(), quality, reviewedAt));
        return card;
    }

    private Card cardById(UUID cardId) {
        Objects.requireNonNull(cardId, "cardId must not be null");
        return cards.stream()
                .filter(card -> card.id().equals(cardId))
                .findFirst()
                .orElseThrow(() -> new CardNotFoundException(id, cardId));
    }

    private boolean containsFront(String front) {
        return cards.stream().anyMatch(card -> card.front().equalsIgnoreCase(front));
    }

    public UUID id() {
        return id;
    }

    public UUID userId() {
        return userId;
    }

    public String name() {
        return name;
    }

    /** Read-only view of the cards; mutations go through aggregate methods. */
    public List<Card> cards() {
        return List.copyOf(cards);
    }

    private static String requireText(String value) {
        Objects.requireNonNull(value, "name must not be null");
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        return trimmed;
    }
}
