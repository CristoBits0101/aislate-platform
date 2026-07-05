package com.aislate.learning.application.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.learning.application.port.in.DeleteUserDataUseCase;
import com.aislate.learning.application.port.out.ClockPort;
import com.aislate.learning.application.port.out.DeckRepositoryPort;
import com.aislate.learning.application.port.out.ProcessedEventsPort;

/**
 * Application service for {@link DeleteUserDataUseCase}: the GDPR erasure
 * step of this service in the choreographed saga.
 *
 * <p>Idempotent by construction: the triggering event id is recorded in the
 * processed-events ledger inside the same transaction as the purge, so a
 * Kafka redelivery is detected and skipped.</p>
 */
@Service
public class DeleteUserDataService implements DeleteUserDataUseCase {

    private static final Logger log = LoggerFactory.getLogger(DeleteUserDataService.class);

    private static final String HANDLED_EVENT_TYPE = "user.deleted.v1";

    private final DeckRepositoryPort deckRepository;
    private final ProcessedEventsPort processedEvents;
    private final ClockPort clock;

    public DeleteUserDataService(
            DeckRepositoryPort deckRepository,
            ProcessedEventsPort processedEvents,
            ClockPort clock) {
        this.deckRepository = deckRepository;
        this.processedEvents = processedEvents;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void deleteUserData(DeleteUserDataCommand command) {
        boolean firstDelivery = processedEvents.markIfNotProcessed(
                command.eventId(), HANDLED_EVENT_TYPE, clock.now());
        if (!firstDelivery) {
            log.info("Event {} already processed, skipping purge for user {}",
                    command.eventId(), command.userId());
            return;
        }
        deckRepository.deleteAllByUserId(command.userId());
        log.info("Purged learning data of user {} (event {})", command.userId(), command.eventId());
    }
}
