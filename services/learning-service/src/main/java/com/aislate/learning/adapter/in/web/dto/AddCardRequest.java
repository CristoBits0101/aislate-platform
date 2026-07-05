package com.aislate.learning.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request body for {@code POST /api/learning/decks/{deckId}/cards}. */
public record AddCardRequest(
        @NotBlank @Size(max = 2000) String front,
        @NotBlank @Size(max = 2000) String back) {
}
