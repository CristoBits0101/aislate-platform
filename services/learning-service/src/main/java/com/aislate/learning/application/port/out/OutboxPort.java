package com.aislate.learning.application.port.out;

import com.aislate.learning.domain.event.DomainEvent;

/**
 * Outbound port: append a domain event to the transactional outbox.
 *
 * <p>The append happens inside the caller's transaction, so the state change
 * and the intent to publish are committed atomically. A separate relay ships
 * the rows to Kafka.</p>
 */
public interface OutboxPort {

    void append(DomainEvent event);
}
