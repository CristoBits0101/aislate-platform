package com.aislate.learning.adapter.in.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request body for
 * {@code POST /api/learning/decks/{deckId}/cards/{cardId}/review}.
 * Quality follows the SM-2 0-5 grading scale.
 */
public record ReviewCardRequest(
        @NotNull @Min(0) @Max(5) Integer quality) {
}
