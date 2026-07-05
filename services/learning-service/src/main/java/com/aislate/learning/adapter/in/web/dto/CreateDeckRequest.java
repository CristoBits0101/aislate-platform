package com.aislate.learning.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request body for {@code POST /api/learning/decks}. */
public record CreateDeckRequest(
        @NotBlank @Size(max = 100) String name) {
}
