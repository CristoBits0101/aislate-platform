package com.aislate.learning.adapter.in.web;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.aislate.learning.adapter.in.web.dto.AddCardRequest;
import com.aislate.learning.adapter.in.web.dto.CardResponse;
import com.aislate.learning.adapter.in.web.dto.CreateDeckRequest;
import com.aislate.learning.adapter.in.web.dto.DeckResponse;
import com.aislate.learning.adapter.in.web.dto.ReviewCardRequest;
import com.aislate.learning.application.port.in.AddCardUseCase;
import com.aislate.learning.application.port.in.AddCardUseCase.AddCardCommand;
import com.aislate.learning.application.port.in.CreateDeckUseCase;
import com.aislate.learning.application.port.in.CreateDeckUseCase.CreateDeckCommand;
import com.aislate.learning.application.port.in.GetDueCardsUseCase;
import com.aislate.learning.application.port.in.GetDueCardsUseCase.GetDueCardsQuery;
import com.aislate.learning.application.port.in.ReviewCardUseCase;
import com.aislate.learning.application.port.in.ReviewCardUseCase.ReviewCardCommand;
import com.aislate.learning.domain.model.Card;
import com.aislate.learning.domain.model.Deck;

import jakarta.validation.Valid;

/**
 * REST adapter for decks and reviews.
 *
 * <p><b>Identity:</b> the caller is identified by the {@code X-User-Id}
 * header. The API gateway has already validated the JWT and forwards the
 * subject in that header, so this service performs no authentication of its
 * own — internal traffic is trusted (see {@code config/} notes).</p>
 */
@RestController
@RequestMapping("/api/learning/decks")
public class LearningController {

    static final String USER_ID_HEADER = "X-User-Id";

    private final CreateDeckUseCase createDeck;
    private final AddCardUseCase addCard;
    private final GetDueCardsUseCase getDueCards;
    private final ReviewCardUseCase reviewCard;
    private final WebMapper mapper;

    public LearningController(
            CreateDeckUseCase createDeck,
            AddCardUseCase addCard,
            GetDueCardsUseCase getDueCards,
            ReviewCardUseCase reviewCard,
            WebMapper mapper) {
        this.createDeck = createDeck;
        this.addCard = addCard;
        this.getDueCards = getDueCards;
        this.reviewCard = reviewCard;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<DeckResponse> createDeck(
            @RequestHeader(USER_ID_HEADER) UUID userId,
            @Valid @RequestBody CreateDeckRequest request) {
        Deck deck = createDeck.createDeck(new CreateDeckCommand(userId, request.name()));
        return ResponseEntity
                .created(URI.create("/api/learning/decks/" + deck.id()))
                .body(mapper.toResponse(deck));
    }

    @PostMapping("/{deckId}/cards")
    public ResponseEntity<CardResponse> addCard(
            @RequestHeader(USER_ID_HEADER) UUID userId,
            @PathVariable UUID deckId,
            @Valid @RequestBody AddCardRequest request) {
        Card card = addCard.addCard(new AddCardCommand(userId, deckId, request.front(), request.back()));
        return ResponseEntity
                .created(URI.create("/api/learning/decks/" + deckId + "/cards/" + card.id()))
                .body(mapper.toResponse(card));
    }

    /**
     * Cards with {@code dueAt <= now}, ordered by due date ascending — the
     * study queue. The ordering comes straight from the {@code (user_id,
     * due_at)} index: a persistent priority queue keyed by urgency.
     */
    @GetMapping("/{deckId}/due")
    public List<CardResponse> dueCards(
            @RequestHeader(USER_ID_HEADER) UUID userId,
            @PathVariable UUID deckId) {
        return getDueCards.getDueCards(new GetDueCardsQuery(userId, deckId)).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @PostMapping("/{deckId}/cards/{cardId}/review")
    public CardResponse review(
            @RequestHeader(USER_ID_HEADER) UUID userId,
            @PathVariable UUID deckId,
            @PathVariable UUID cardId,
            @Valid @RequestBody ReviewCardRequest request) {
        Card card = reviewCard.reviewCard(new ReviewCardCommand(userId, deckId, cardId, request.quality()));
        return mapper.toResponse(card);
    }
}
