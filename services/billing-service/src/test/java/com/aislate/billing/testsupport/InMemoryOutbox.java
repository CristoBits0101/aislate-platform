package com.aislate.billing.testsupport;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.aislate.billing.command.outbox.OutboxEvent;
import com.aislate.billing.command.outbox.OutboxRepository;

/** In-memory fake of the transactional outbox. */
public class InMemoryOutbox implements OutboxRepository {

    private final List<OutboxEvent> events = new ArrayList<>();

    @Override
    public OutboxEvent save(OutboxEvent event) {
        events.removeIf(existing -> existing.id().equals(event.id()));
        events.add(event);
        return event;
    }

    @Override
    public List<OutboxEvent> findTop50ByPublishedAtIsNullOrderByCreatedAtAsc() {
        return events.stream()
                .filter(event -> event.publishedAt() == null)
                .sorted(Comparator.comparing(OutboxEvent::createdAt))
                .limit(50)
                .toList();
    }

    public List<OutboxEvent> all() {
        return List.copyOf(events);
    }
}
