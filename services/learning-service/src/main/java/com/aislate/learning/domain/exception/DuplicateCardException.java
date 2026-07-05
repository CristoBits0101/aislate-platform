package com.aislate.learning.domain.exception;

import java.util.UUID;

/** Raised when a deck already contains a card with the same front text. */
public class DuplicateCardException extends DomainException {

    public DuplicateCardException(UUID deckId, String front) {
        super("Deck " + deckId + " already contains a card with front \"" + front + "\"");
    }
}
