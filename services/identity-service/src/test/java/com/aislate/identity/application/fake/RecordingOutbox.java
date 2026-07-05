package com.aislate.identity.application.fake;

import java.util.ArrayList;
import java.util.List;

import com.aislate.identity.application.port.out.OutboxPort;
import com.aislate.identity.domain.event.DomainEvent;

/** Fake outbox capturing appended events for assertions. */
public class RecordingOutbox implements OutboxPort {

    private final List<DomainEvent> events = new ArrayList<>();

    @Override
    public void append(DomainEvent event) {
        events.add(event);
    }

    public List<DomainEvent> events() {
        return List.copyOf(events);
    }
}
