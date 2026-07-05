package com.aislate.learning.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.aislate.learning.application.exception.DeckNotFoundException;
import com.aislate.learning.application.fake.FixedClock;
import com.aislate.learning.application.fake.InMemoryDeckRepository;
import com.aislate.learning.application.fake.RecordingOutbox;
import com.aislate.learning.application.port.in.ReviewCardUseCase.ReviewCardCommand;
import com.aislate.learning.domain.event.CardReviewed;
import com.aislate.learning.domain.exception.CardNotFoundException;
import com.aislate.learning.domain.exception.InvalidQualityException;
import com.aislate.learning.domain.model.Card;
import com.aislate.learning.domain.model.Deck;
import com.aislate.learning.domain.scheduling.Sm2Algorithm;

class ReviewCardServiceTest {

    private static final Instant NOW = Instant.parse("2026-07-01T10:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();

    private InMemoryDeckRepository deckRepository;
    private RecordingOutbox outbox;
    private ReviewCardService service;

    private Deck deck;
    private Card card;

    @BeforeEach
    void setUp() {
        deckRepository = new InMemoryDeckRepository();
        outbox = new RecordingOutbox();
        service = new ReviewCardService(deckRepository, outbox, new FixedClock(NOW), new Sm2Algorithm());

        deck = Deck.create(USER_ID, "Spanish vocabulary");
        card = deck.addCard("hola", "hello", NOW.minus(1, ChronoUnit.DAYS));
        deckRepository.save(deck);
    }

    @Test
    @DisplayName("applies SM-2, persists the new schedule and emits learning.card-reviewed.v1")
    void reviewUpdatesStateAndEmitsEvent() {
        Card reviewed = service.reviewCard(new ReviewCardCommand(USER_ID, deck.id(), card.id(), 5));

        // Card rescheduled by SM-2: first success -> 1 day, EF 2.5 + 0.1
        assertEquals(2.6, reviewed.reviewState().easinessFactor(), 1e-9);
        assertEquals(1, reviewed.reviewState().repetitions());
        assertEquals(1, reviewed.reviewState().intervalDays());
        assertEquals(NOW.plus(1, ChronoUnit.DAYS), reviewed.reviewState().dueAt());

        // The persisted aggregate holds the same state
        Card persisted = deckRepository.findByIdAndUserId(deck.id(), USER_ID)
                .orElseThrow().cards().get(0);
        assertEquals(reviewed.reviewState(), persisted.reviewState());

        // Outbox received exactly one event with the contract payload
        assertEquals(1, outbox.events().size());
        CardReviewed event = (CardReviewed) outbox.events().get(0);
        assertEquals("learning.card-reviewed.v1", event.eventType());
        assertEquals(USER_ID, event.userId());
        assertEquals(deck.id(), event.deckId());
        assertEquals(card.id(), event.cardId());
        assertEquals(5, event.quality());
        assertEquals(NOW, event.reviewedAt());
        assertEquals(NOW.plus(1, ChronoUnit.DAYS), event.nextDueAt());
        assertEquals(deck.id().toString(), event.aggregateId());
    }

    @Test
    @DisplayName("a failed review resets the schedule and is still published")
    void failedReviewIsPublishedToo() {
        Card reviewed = service.reviewCard(new ReviewCardCommand(USER_ID, deck.id(), card.id(), 1));

        assertEquals(0, reviewed.reviewState().repetitions());
        assertEquals(1, reviewed.reviewState().intervalDays());
        assertEquals(1, outbox.events().size());
        assertEquals(1, ((CardReviewed) outbox.events().get(0)).quality());
    }

    @Test
    @DisplayName("unknown deck -> DeckNotFoundException, no event")
    void unknownDeckFails() {
        assertThrows(DeckNotFoundException.class,
                () -> service.reviewCard(new ReviewCardCommand(USER_ID, UUID.randomUUID(), card.id(), 4)));
        assertTrue(outbox.events().isEmpty());
    }

    @Test
    @DisplayName("someone else's deck -> DeckNotFoundException (no ownership leak)")
    void foreignDeckLooksLikeMissing() {
        assertThrows(DeckNotFoundException.class,
                () -> service.reviewCard(new ReviewCardCommand(UUID.randomUUID(), deck.id(), card.id(), 4)));
        assertTrue(outbox.events().isEmpty());
    }

    @Test
    @DisplayName("unknown card -> CardNotFoundException, no event")
    void unknownCardFails() {
        assertThrows(CardNotFoundException.class,
                () -> service.reviewCard(new ReviewCardCommand(USER_ID, deck.id(), UUID.randomUUID(), 4)));
        assertTrue(outbox.events().isEmpty());
    }

    @Test
    @DisplayName("invalid quality -> InvalidQualityException, no event and no state change")
    void invalidQualityFails() {
        assertThrows(InvalidQualityException.class,
                () -> service.reviewCard(new ReviewCardCommand(USER_ID, deck.id(), card.id(), 6)));

        assertTrue(outbox.events().isEmpty());
        Card persisted = deckRepository.findByIdAndUserId(deck.id(), USER_ID)
                .orElseThrow().cards().get(0);
        assertEquals(0, persisted.reviewState().repetitions());
    }
}
