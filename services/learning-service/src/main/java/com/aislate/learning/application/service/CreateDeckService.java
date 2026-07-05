package com.aislate.learning.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.learning.application.port.in.CreateDeckUseCase;
import com.aislate.learning.application.port.out.DeckRepositoryPort;
import com.aislate.learning.domain.model.Deck;

/** Application service for {@link CreateDeckUseCase}. */
@Service
public class CreateDeckService implements CreateDeckUseCase {

    private final DeckRepositoryPort deckRepository;

    public CreateDeckService(DeckRepositoryPort deckRepository) {
        this.deckRepository = deckRepository;
    }

    @Override
    @Transactional
    public Deck createDeck(CreateDeckCommand command) {
        Deck deck = Deck.create(command.userId(), command.name());
        deckRepository.save(deck);
        return deck;
    }
}
