package com.aislate.content.shared.events;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.aislate.content.shared.ContentType;
import com.aislate.content.shared.outbox.OutboxEvent;
import com.aislate.content.shared.outbox.OutboxRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Single writer of {@code content.published.v1} payloads
 * ({@code contracts/events/content.published.v1.schema.json}). Slices call
 * this inside their publish transaction, so the event row commits atomically
 * with the status change — the producing half of the Transactional Outbox.
 */
@Component
public class ContentEventPublisher {

    private final OutboxRepository outbox;
    private final ObjectMapper objectMapper;

    public ContentEventPublisher(OutboxRepository outbox, ObjectMapper objectMapper) {
        this.outbox = outbox;
        this.objectMapper = objectMapper;
    }

    public void contentPublished(UUID userId, UUID contentId, ContentType contentType, Instant publishedAt) {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("userId", userId.toString());
        payload.put("contentId", contentId.toString());
        payload.put("contentType", contentType.name());
        payload.put("publishedAt", publishedAt.toString());
        outbox.save(OutboxEvent.of(EventTypes.CONTENT_PUBLISHED, contentId.toString(), payload.toString()));
    }
}
