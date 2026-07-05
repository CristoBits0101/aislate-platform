package com.aislate.identity.application.port.out;

import com.aislate.identity.domain.event.DomainEvent;

/**
 * Outbound port of the transactional outbox.
 *
 * <p>Appending happens inside the caller's database transaction, so the
 * event is persisted atomically with the state change that produced it. A
 * background relay later publishes pending rows to the message broker.</p>
 */
public interface OutboxPort {

    void append(DomainEvent event);
}
