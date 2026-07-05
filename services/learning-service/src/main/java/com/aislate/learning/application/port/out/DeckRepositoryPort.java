package com.aislate.learning.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.aislate.learning.domain.model.Card;
import com.aislate.learning.domain.model.Deck;

/** Outbound port: persistence of the {@link Deck} aggregate. */
public interface DeckRepositoryPort {

    /** Inserts or updates the aggregate and its cards. */
    void save(Deck deck);

    /**
     * Loads a deck only when it belongs to {@code userId}, so ownership
     * checks cannot be forgotten by callers.
     */
    Optional<Deck> findByIdAndUserId(UUID deckId, UUID userId);

    /** Cheap existence/ownership check without loading the aggregate. */
    boolean existsByIdAndUserId(UUID deckId, UUID userId);

    /**
     * Cards of the deck with {@code dueAt <= asOf}, ordered by due date
     * ascending. Backed by the {@code (user_id, due_at)} index, which acts
     * as a persistent priority queue over the user's cards.
     */
    List<Card> findDueCards(UUID deckId, UUID userId, Instant asOf);

    /** Removes every deck and card owned by the user (GDPR erasure). */
    void deleteAllByUserId(UUID userId);
}
