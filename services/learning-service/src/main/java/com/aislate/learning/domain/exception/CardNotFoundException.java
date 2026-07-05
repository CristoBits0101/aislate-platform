package com.aislate.learning.domain.exception;

import java.util.UUID;

/** Raised when a referenced card does not belong to the deck. */
public class CardNotFoundException extends DomainException {

    public CardNotFoundException(UUID deckId, UUID cardId) {
        super("Card " + cardId + " does not exist in deck " + deckId);
    }
}
