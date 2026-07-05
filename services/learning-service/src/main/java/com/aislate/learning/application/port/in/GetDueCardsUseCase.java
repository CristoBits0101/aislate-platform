package com.aislate.learning.application.port.in;

import java.util.List;
import java.util.UUID;

import com.aislate.learning.domain.model.Card;

/**
 * Inbound port: list the cards of a deck that are due for review,
 * ordered by due date ascending (most overdue first).
 */
public interface GetDueCardsUseCase {

    List<Card> getDueCards(GetDueCardsQuery query);

    record GetDueCardsQuery(UUID userId, UUID deckId) {
    }
}
