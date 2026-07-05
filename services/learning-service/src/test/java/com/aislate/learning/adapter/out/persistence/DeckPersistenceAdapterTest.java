package com.aislate.learning.adapter.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.aislate.learning.domain.model.Card;
import com.aislate.learning.domain.model.Deck;
import com.aislate.learning.domain.model.ReviewState;
import com.aislate.learning.domain.scheduling.Sm2Algorithm;

/**
 * Adapter tests against in-memory H2 (no Docker): domain-JPA mapping
 * roundtrip and the due-cards query that leans on the (user_id, due_at)
 * index — the persistent priority queue.
 */
@DataJpaTest
@Import(DeckPersistenceAdapter.class)
class DeckPersistenceAdapterTest {

    private static final Instant NOW = Instant.parse("2026-07-01T10:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();

    @Autowired
    private DeckPersistenceAdapter adapter;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    @DisplayName("save and reload roundtrips the aggregate, cards and review state")
    void saveAndReloadRoundtrip() {
        Deck deck = Deck.create(USER_ID, "Spanish vocabulary");
        deck.addCard("hola", "hello", NOW);
        deck.addCard("adios", "goodbye", NOW);

        adapter.save(deck);
        entityManager.flush();
        entityManager.clear();

        Deck reloaded = adapter.findByIdAndUserId(deck.id(), USER_ID).orElseThrow();
        assertEquals(deck.id(), reloaded.id());
        assertEquals(USER_ID, reloaded.userId());
        assertEquals("Spanish vocabulary", reloaded.name());
        assertEquals(2, reloaded.cards().size());

        Card hola = reloaded.cards().stream()
                .filter(card -> card.front().equals("hola"))
                .findFirst().orElseThrow();
        assertEquals("hello", hola.back());
        assertEquals(ReviewState.initial(NOW), hola.reviewState());
    }

    @Test
    @DisplayName("a review persists the new SM-2 schedule on the existing row")
    void reviewIsPersisted() {
        Deck deck = Deck.create(USER_ID, "Spanish vocabulary");
        Card card = deck.addCard("hola", "hello", NOW);
        adapter.save(deck);
        entityManager.flush();
        entityManager.clear();

        Deck loaded = adapter.findByIdAndUserId(deck.id(), USER_ID).orElseThrow();
        loaded.reviewCard(card.id(), 5, NOW, new Sm2Algorithm());
        adapter.save(loaded);
        entityManager.flush();
        entityManager.clear();

        Deck reloaded = adapter.findByIdAndUserId(deck.id(), USER_ID).orElseThrow();
        ReviewState state = reloaded.cards().get(0).reviewState();
        assertEquals(2.6, state.easinessFactor(), 1e-9);
        assertEquals(1, state.repetitions());
        assertEquals(1, state.intervalDays());
        assertEquals(NOW.plus(1, ChronoUnit.DAYS), state.dueAt());
    }

    @Test
    @DisplayName("due cards are filtered by dueAt <= now and ordered by dueAt ascending")
    void dueCardsAreFilteredAndOrdered() {
        Deck deck = Deck.restore(UUID.randomUUID(), USER_ID, "Ordered deck", List.of(
                cardDueAt("overdue-by-2-days", NOW.minus(2, ChronoUnit.DAYS)),
                cardDueAt("due-in-future", NOW.plus(3, ChronoUnit.DAYS)),
                cardDueAt("due-right-now", NOW),
                cardDueAt("overdue-by-5-days", NOW.minus(5, ChronoUnit.DAYS))));
        adapter.save(deck);
        entityManager.flush();
        entityManager.clear();

        List<Card> due = adapter.findDueCards(deck.id(), USER_ID, NOW);

        assertEquals(
                List.of("overdue-by-5-days", "overdue-by-2-days", "due-right-now"),
                due.stream().map(Card::front).toList(),
                "most overdue first, future cards excluded");
    }

    @Test
    @DisplayName("due cards of another user's deck are not visible")
    void dueCardsAreScopedByUser() {
        Deck deck = Deck.restore(UUID.randomUUID(), USER_ID, "Private deck",
                List.of(cardDueAt("mine", NOW.minus(1, ChronoUnit.DAYS))));
        adapter.save(deck);
        entityManager.flush();
        entityManager.clear();

        assertTrue(adapter.findDueCards(deck.id(), UUID.randomUUID(), NOW).isEmpty());
    }

    @Test
    @DisplayName("deleteAllByUserId purges the user's decks and cards, and only those")
    void deleteAllByUserIdPurges() {
        UUID otherUser = UUID.randomUUID();
        Deck mine = Deck.create(USER_ID, "Mine");
        mine.addCard("hola", "hello", NOW);
        Deck theirs = Deck.create(otherUser, "Theirs");
        theirs.addCard("bonjour", "hello", NOW);
        adapter.save(mine);
        adapter.save(theirs);
        entityManager.flush();
        entityManager.clear();

        adapter.deleteAllByUserId(USER_ID);
        entityManager.flush();
        entityManager.clear();

        assertFalse(adapter.existsByIdAndUserId(mine.id(), USER_ID));
        assertTrue(adapter.existsByIdAndUserId(theirs.id(), otherUser));
        assertEquals(1, adapter.findDueCards(theirs.id(), otherUser, NOW).size());
    }

    private Card cardDueAt(String front, Instant dueAt) {
        return Card.restore(UUID.randomUUID(), front, "back of " + front,
                new ReviewState(2.5, 1, 1, dueAt));
    }
}
