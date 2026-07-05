package com.aislate.learning.adapter.in.web.dto;

import java.util.UUID;

/** Representation of a deck returned by the API. */
public record DeckResponse(UUID id, UUID userId, String name, int cardCount) {
}
