package com.aislate.learning.application.exception;

import java.util.UUID;

/**
 * Raised when a deck does not exist or does not belong to the caller.
 *
 * <p>Both cases map to 404 on purpose: revealing that a deck exists but is
 * owned by someone else would leak information.</p>
 */
public class DeckNotFoundException extends RuntimeException {

    public DeckNotFoundException(UUID deckId) {
        super("Deck " + deckId + " not found");
    }
}
