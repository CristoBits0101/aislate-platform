package com.aislate.learning.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.aislate.learning.domain.exception.CardNotFoundException;
import com.aislate.learning.domain.exception.DeckFullException;
import com.aislate.learning.domain.exception.DuplicateCardException;
import com.aislate.learning.domain.scheduling.Sm2Algorithm;

/** Invariants of the {@link Deck} aggregate. */
class DeckTest {

    private static final Instant NOW = Instant.parse("2026-07-01T10:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();

    private final Sm2Algorithm algorithm = new Sm2Algorithm();

    @Test
    @DisplayName("a new card starts with the SM-2 initial state and is immediately due")
    void newCardIsImmediatelyDue() {
        Deck deck = Deck.create(USER_ID, "Spanish vocabulary");

        Card card = deck.addCard("hola", "hello", NOW);

        assertEquals(ReviewState.INITIAL_EASINESS_FACTOR, card.reviewState().easinessFactor());
        assertEquals(0, card.reviewState().repetitions());
        assertEquals(0, card.reviewState().intervalDays());
        assertEquals(NOW, card.reviewState().dueAt());
        assertEquals(1, deck.cards().size());
    }

    @Test
    @DisplayName("rejects a duplicate front text")
    void rejectsDuplicateFront() {
        Deck deck = Deck.create(USER_ID, "Spanish vocabulary");
        deck.addCard("hola", "hello", NOW);

        assertThrows(DuplicateCardException.class, () -> deck.addCard("hola", "hi", NOW));
    }

    @Test
    @DisplayName("duplicate detection ignores case and surrounding whitespace")
    void duplicateDetectionNormalizes() {
        Deck deck = Deck.create(USER_ID, "Spanish vocabulary");
        deck.addCard("hola", "hello", NOW);

        assertThrows(DuplicateCardException.class, () -> deck.addCard("  HOLA  ", "hi", NOW));
    }

    @Test
    @DisplayName("holds at most 1000 cards")
    void rejectsCardBeyondMaximum() {
        Deck deck = Deck.create(USER_ID, "Huge deck");
        for (int i = 0; i < Deck.MAX_CARDS; i++) {
            deck.addCard("front-" + i, "back-" + i, NOW);
        }

        assertEquals(Deck.MAX_CARDS, deck.cards().size());
        assertThrows(DeckFullException.class, () -> deck.addCard("one-too-many", "back", NOW));
    }

    @Test
    @DisplayName("reviewing a card replaces its state with the SM-2 result")
    void reviewUpdatesCardState() {
        Deck deck = Deck.create(USER_ID, "Spanish vocabulary");
        Card card = deck.addCard("hola", "hello", NOW);

        Card reviewed = deck.reviewCard(card.id(), 5, NOW, algorithm);

        assertEquals(card.id(), reviewed.id());
        assertEquals(1, reviewed.reviewState().repetitions());
        assertEquals(1, reviewed.reviewState().intervalDays());
        assertEquals(NOW.plus(1, ChronoUnit.DAYS), reviewed.reviewState().dueAt());
    }

    @Test
    @DisplayName("reviewing an unknown card fails")
    void reviewUnknownCardFails() {
        Deck deck = Deck.create(USER_ID, "Spanish vocabulary");
        deck.addCard("hola", "hello", NOW);

        assertThrows(CardNotFoundException.class,
                () -> deck.reviewCard(UUID.randomUUID(), 5, NOW, algorithm));
    }

    @Test
    @DisplayName("the cards view is read-only")
    void cardsViewIsReadOnly() {
        Deck deck = Deck.create(USER_ID, "Spanish vocabulary");
        Card card = deck.addCard("hola", "hello", NOW);

        assertThrows(UnsupportedOperationException.class, () -> deck.cards().remove(card));
    }
}
