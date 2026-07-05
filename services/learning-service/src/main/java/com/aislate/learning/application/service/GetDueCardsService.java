package com.aislate.learning.application.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.learning.application.exception.DeckNotFoundException;
import com.aislate.learning.application.port.in.GetDueCardsUseCase;
import com.aislate.learning.application.port.out.ClockPort;
import com.aislate.learning.application.port.out.DeckRepositoryPort;
import com.aislate.learning.domain.model.Card;

/**
 * Application service for {@link GetDueCardsUseCase}.
 *
 * <p>The due query is pushed down to the persistence adapter instead of
 * filtering the aggregate in memory: the {@code (user_id, due_at)} index is
 * effectively a persistent priority queue, so "what should I study next"
 * is an index range scan already sorted by urgency.</p>
 */
@Service
public class GetDueCardsService implements GetDueCardsUseCase {

    private final DeckRepositoryPort deckRepository;
    private final ClockPort clock;

    public GetDueCardsService(DeckRepositoryPort deckRepository, ClockPort clock) {
        this.deckRepository = deckRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Card> getDueCards(GetDueCardsQuery query) {
        if (!deckRepository.existsByIdAndUserId(query.deckId(), query.userId())) {
            throw new DeckNotFoundException(query.deckId());
        }
        return deckRepository.findDueCards(query.deckId(), query.userId(), clock.now());
    }
}
