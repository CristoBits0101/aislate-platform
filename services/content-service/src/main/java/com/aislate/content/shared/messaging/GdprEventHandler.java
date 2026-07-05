package com.aislate.content.shared.messaging;

import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.content.shared.events.EventTypes;
import com.aislate.content.shared.idempotency.ProcessedEvent;
import com.aislate.content.shared.idempotency.ProcessedEventRepository;

/**
 * GDPR erasure step of the user-deletion saga, choreographed through
 * {@code user.deleted.v1}: identity-service publishes the event and every
 * service owning personal data erases its share independently.
 *
 * <p>Idempotent Consumer: the eventId is checked against and recorded in
 * {@code processed_events} inside the same transaction as the deletes, so a
 * Kafka redelivery is a no-op. Kafka-agnostic and built on fakeable
 * interfaces, so it is unit-testable without a broker.
 */
@Component
public class GdprEventHandler {

    private static final Logger log = LoggerFactory.getLogger(GdprEventHandler.class);

    private final ProcessedEventRepository processedEvents;
    private final List<UserContentEraser> erasers;
    private final EnvelopeParser parser;

    public GdprEventHandler(
            ProcessedEventRepository processedEvents,
            List<UserContentEraser> erasers,
            EnvelopeParser parser) {
        this.processedEvents = processedEvents;
        this.erasers = erasers;
        this.parser = parser;
    }

    @Transactional
    public void handle(EventEnvelope envelope) {
        if (!EventTypes.USER_DELETED.equals(envelope.eventType())) {
            log.debug("Ignoring unsupported event type {} ({})", envelope.eventType(), envelope.eventId());
            return;
        }
        if (processedEvents.existsById(envelope.eventId())) {
            log.debug("Skipping duplicate event {} ({})", envelope.eventId(), envelope.eventType());
            return;
        }
        UserDeletedPayload payload = parser.payload(envelope, UserDeletedPayload.class);

        long erased = 0;
        for (UserContentEraser eraser : erasers) {
            erased += eraser.eraseFor(payload.userId());
        }
        log.info("Erased {} content rows for user {} (reason {})", erased, payload.userId(), payload.reason());

        processedEvents.save(new ProcessedEvent(envelope.eventId(), Instant.now()));
    }
}
