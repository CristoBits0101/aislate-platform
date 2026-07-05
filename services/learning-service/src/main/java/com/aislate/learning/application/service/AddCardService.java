package com.aislate.learning.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.learning.application.exception.DeckNotFoundException;
import com.aislate.learning.application.port.in.AddCardUseCase;
import com.aislate.learning.application.port.out.ClockPort;
import com.aislate.learning.application.port.out.DeckRepositoryPort;
import com.aislate.learning.domain.model.Card;
import com.aislate.learning.domain.model.Deck;

/**
 * Application service for {@link AddCardUseCase}: loads the aggregate, lets
 * it enforce its invariants (size limit, unique front) and persists it.
 */
@Service
public class AddCardService implements AddCardUseCase {

    private final DeckRepositoryPort deckRepository;
    private final ClockPort clock;

    public AddCardService(DeckRepositoryPort deckRepository, ClockPort clock) {
        this.deckRepository = deckRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Card addCard(AddCardCommand command) {
        Deck deck = deckRepository.findByIdAndUserId(command.deckId(), command.userId())
                .orElseThrow(() -> new DeckNotFoundException(command.deckId()));
        Card card = deck.addCard(command.front(), command.back(), clock.now());
        deckRepository.save(deck);
        return card;
    }
}
