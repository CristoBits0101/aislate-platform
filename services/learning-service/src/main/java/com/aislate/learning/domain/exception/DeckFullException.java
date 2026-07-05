package com.aislate.learning.domain.exception;

import java.util.UUID;

/** Raised when adding a card to a deck that already holds the maximum. */
public class DeckFullException extends DomainException {

    public DeckFullException(UUID deckId, int maxCards) {
        super("Deck " + deckId + " is full, it already holds the maximum of " + maxCards + " cards");
    }
}
