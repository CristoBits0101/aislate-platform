package com.aislate.learning.application.fake;

import java.util.ArrayList;
import java.util.List;

import com.aislate.learning.application.port.out.OutboxPort;
import com.aislate.learning.domain.event.DomainEvent;

/** Records appended events so tests can assert on the published payloads. */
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
