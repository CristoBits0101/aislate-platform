package com.aislate.learning.application.port.in;

import java.util.UUID;

import com.aislate.learning.domain.model.Card;

/** Inbound port: add a flashcard to one of the user's decks. */
public interface AddCardUseCase {

    Card addCard(AddCardCommand command);

    record AddCardCommand(UUID userId, UUID deckId, String front, String back) {
    }
}
