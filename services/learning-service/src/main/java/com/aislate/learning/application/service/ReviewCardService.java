package com.aislate.learning.application.service;

import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.learning.application.exception.DeckNotFoundException;
import com.aislate.learning.application.port.in.ReviewCardUseCase;
import com.aislate.learning.application.port.out.ClockPort;
import com.aislate.learning.application.port.out.DeckRepositoryPort;
import com.aislate.learning.application.port.out.OutboxPort;
import com.aislate.learning.domain.event.CardReviewed;
import com.aislate.learning.domain.model.Card;
import com.aislate.learning.domain.model.Deck;
import com.aislate.learning.domain.scheduling.Sm2Algorithm;

/**
 * Application service for {@link ReviewCardUseCase}.
 *
 * <p>Loads the deck, lets the aggregate apply {@link Sm2Algorithm} to the
 * card, persists the new state and appends {@code learning.card-reviewed.v1}
 * to the outbox — all in one transaction, so the reschedule and the event
 * are committed atomically (transactional outbox).</p>
 */
@Service
public class ReviewCardService implements ReviewCardUseCase {

    private final DeckRepositoryPort deckRepository;
    private final OutboxPort outbox;
    private final ClockPort clock;
    private final Sm2Algorithm algorithm;

    public ReviewCardService(
            DeckRepositoryPort deckRepository,
            OutboxPort outbox,
            ClockPort clock,
            Sm2Algorithm algorithm) {
        this.deckRepository = deckRepository;
        this.outbox = outbox;
        this.clock = clock;
        this.algorithm = algorithm;
    }

    @Override
    @Transactional
    public Card reviewCard(ReviewCardCommand command) {
        Deck deck = deckRepository.findByIdAndUserId(command.deckId(), command.userId())
                .orElseThrow(() -> new DeckNotFoundException(command.deckId()));

        Instant reviewedAt = clock.now();
        Card card = deck.reviewCard(command.cardId(), command.quality(), reviewedAt, algorithm);
        deckRepository.save(deck);

        outbox.append(CardReviewed.of(
                command.userId(),
                command.deckId(),
                card.id(),
                command.quality(),
                card.reviewState().dueAt(),
                reviewedAt));
        return card;
    }
}
