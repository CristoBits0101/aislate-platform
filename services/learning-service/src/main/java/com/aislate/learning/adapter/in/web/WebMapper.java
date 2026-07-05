package com.aislate.learning.adapter.in.web;

import org.springframework.stereotype.Component;

import com.aislate.learning.adapter.in.web.dto.CardResponse;
import com.aislate.learning.adapter.in.web.dto.DeckResponse;
import com.aislate.learning.domain.model.Card;
import com.aislate.learning.domain.model.Deck;
import com.aislate.learning.domain.model.ReviewState;

/** Maps domain objects to web DTOs, keeping the domain out of the wire. */
@Component
public class WebMapper {

    public DeckResponse toResponse(Deck deck) {
        return new DeckResponse(deck.id(), deck.userId(), deck.name(), deck.cards().size());
    }

    public CardResponse toResponse(Card card) {
        ReviewState state = card.reviewState();
        return new CardResponse(
                card.id(),
                card.front(),
                card.back(),
                state.easinessFactor(),
                state.repetitions(),
                state.intervalDays(),
                state.dueAt());
    }
}
