package com.aislate.learning.application.port.in;

import java.util.UUID;

import com.aislate.learning.domain.model.Deck;

/** Inbound port: create a new empty deck for a user. */
public interface CreateDeckUseCase {

    Deck createDeck(CreateDeckCommand command);

    record CreateDeckCommand(UUID userId, String name) {
    }
}
