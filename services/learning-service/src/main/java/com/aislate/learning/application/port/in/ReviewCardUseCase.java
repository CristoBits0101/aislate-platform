package com.aislate.learning.application.port.in;

import java.util.UUID;

import com.aislate.learning.domain.model.Card;

/**
 * Inbound port: grade a card review with an SM-2 quality (0-5), reschedule
 * the card and publish {@code learning.card-reviewed.v1}.
 */
public interface ReviewCardUseCase {

    Card reviewCard(ReviewCardCommand command);

    record ReviewCardCommand(UUID userId, UUID deckId, UUID cardId, int quality) {
    }
}
