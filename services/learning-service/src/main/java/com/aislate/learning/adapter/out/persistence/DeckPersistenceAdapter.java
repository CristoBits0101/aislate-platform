package com.aislate.learning.adapter.out.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.aislate.learning.application.port.out.DeckRepositoryPort;
import com.aislate.learning.domain.model.Card;
import com.aislate.learning.domain.model.Deck;
import com.aislate.learning.domain.model.ReviewState;

/**
 * Persistence adapter mapping the pure domain aggregate to JPA entities.
 *
 * <p>On save, the existing entity graph is reconciled with the aggregate
 * (update in place, insert new cards, remove vanished ones) so Hibernate's
 * dirty checking and the deck's optimistic {@code @Version} keep working.</p>
 */
@Component
public class DeckPersistenceAdapter implements DeckRepositoryPort {

    private final SpringDataDeckRepository deckRepository;
    private final SpringDataCardRepository cardRepository;

    public DeckPersistenceAdapter(
            SpringDataDeckRepository deckRepository,
            SpringDataCardRepository cardRepository) {
        this.deckRepository = deckRepository;
        this.cardRepository = cardRepository;
    }

    @Override
    public void save(Deck deck) {
        DeckJpaEntity entity = deckRepository.findById(deck.id())
                .map(existing -> reconcile(existing, deck))
                .orElseGet(() -> toNewEntity(deck));
        deckRepository.save(entity);
    }

    @Override
    public Optional<Deck> findByIdAndUserId(UUID deckId, UUID userId) {
        return deckRepository.findByIdAndUserId(deckId, userId).map(this::toDomain);
    }

    @Override
    public boolean existsByIdAndUserId(UUID deckId, UUID userId) {
        return deckRepository.existsByIdAndUserId(deckId, userId);
    }

    @Override
    public List<Card> findDueCards(UUID deckId, UUID userId, Instant asOf) {
        return cardRepository
                .findByDeckIdAndUserIdAndDueAtLessThanEqualOrderByDueAtAsc(deckId, userId, asOf)
                .stream()
                .map(this::toDomainCard)
                .toList();
    }

    @Override
    public void deleteAllByUserId(UUID userId) {
        // Cards first: the bulk JPQL delete bypasses cascade semantics.
        cardRepository.deleteAllByUserIdInBulk(userId);
        deckRepository.deleteAllByUserIdInBulk(userId);
    }

    private DeckJpaEntity toNewEntity(Deck deck) {
        DeckJpaEntity entity = new DeckJpaEntity(deck.id(), deck.userId(), deck.name());
        deck.cards().forEach(card -> entity.addCard(toNewCardEntity(deck, card)));
        return entity;
    }

    private DeckJpaEntity reconcile(DeckJpaEntity entity, Deck deck) {
        entity.setName(deck.name());

        Map<UUID, Card> domainCards = deck.cards().stream()
                .collect(Collectors.toMap(Card::id, Function.identity()));

        // Update existing cards and drop the ones removed from the aggregate
        entity.getCards().removeIf(cardEntity -> {
            Card domainCard = domainCards.remove(cardEntity.getId());
            if (domainCard == null) {
                return true;
            }
            ReviewState state = domainCard.reviewState();
            cardEntity.updateSchedule(
                    state.easinessFactor(), state.repetitions(), state.intervalDays(), state.dueAt());
            return false;
        });

        // Whatever remains in the map is new
        domainCards.values().forEach(card -> entity.addCard(toNewCardEntity(deck, card)));
        return entity;
    }

    private CardJpaEntity toNewCardEntity(Deck deck, Card card) {
        ReviewState state = card.reviewState();
        return new CardJpaEntity(
                card.id(),
                deck.userId(),
                card.front(),
                card.back(),
                state.easinessFactor(),
                state.repetitions(),
                state.intervalDays(),
                state.dueAt());
    }

    private Deck toDomain(DeckJpaEntity entity) {
        List<Card> cards = entity.getCards().stream()
                .map(this::toDomainCard)
                .toList();
        return Deck.restore(entity.getId(), entity.getUserId(), entity.getName(), cards);
    }

    private Card toDomainCard(CardJpaEntity entity) {
        return Card.restore(
                entity.getId(),
                entity.getFront(),
                entity.getBack(),
                new ReviewState(
                        entity.getEasinessFactor(),
                        entity.getRepetitions(),
                        entity.getIntervalDays(),
                        entity.getDueAt()));
    }
}
