package com.aislate.learning.application.fake;

import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.aislate.learning.application.port.out.DeckRepositoryPort;
import com.aislate.learning.domain.model.Card;
import com.aislate.learning.domain.model.Deck;

/** In-memory {@link DeckRepositoryPort} for application-layer tests. */
public class InMemoryDeckRepository implements DeckRepositoryPort {

    private final Map<UUID, Deck> decks = new LinkedHashMap<>();
    private int purgeInvocations = 0;

    @Override
    public void save(Deck deck) {
        decks.put(deck.id(), deck);
    }

    @Override
    public Optional<Deck> findByIdAndUserId(UUID deckId, UUID userId) {
        return Optional.ofNullable(decks.get(deckId))
                .filter(deck -> deck.userId().equals(userId));
    }

    @Override
    public boolean existsByIdAndUserId(UUID deckId, UUID userId) {
        return findByIdAndUserId(deckId, userId).isPresent();
    }

    @Override
    public List<Card> findDueCards(UUID deckId, UUID userId, Instant asOf) {
        return findByIdAndUserId(deckId, userId).stream()
                .flatMap(deck -> deck.cards().stream())
                .filter(card -> !card.reviewState().dueAt().isAfter(asOf))
                .sorted(Comparator.comparing(card -> card.reviewState().dueAt()))
                .toList();
    }

    @Override
    public void deleteAllByUserId(UUID userId) {
        purgeInvocations++;
        decks.values().removeIf(deck -> deck.userId().equals(userId));
    }

    public int purgeInvocations() {
        return purgeInvocations;
    }

    public boolean hasDecksOf(UUID userId) {
        return decks.values().stream().anyMatch(deck -> deck.userId().equals(userId));
    }
}
