package com.aislate.learning.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.aislate.learning.application.fake.FixedClock;
import com.aislate.learning.application.fake.InMemoryDeckRepository;
import com.aislate.learning.application.fake.InMemoryProcessedEvents;
import com.aislate.learning.application.port.in.DeleteUserDataUseCase.DeleteUserDataCommand;
import com.aislate.learning.domain.model.Deck;

class DeleteUserDataServiceTest {

    private static final Instant NOW = Instant.parse("2026-07-01T10:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID OTHER_USER_ID = UUID.randomUUID();

    private InMemoryDeckRepository deckRepository;
    private DeleteUserDataService service;

    @BeforeEach
    void setUp() {
        deckRepository = new InMemoryDeckRepository();
        service = new DeleteUserDataService(
                deckRepository, new InMemoryProcessedEvents(), new FixedClock(NOW));

        deckRepository.save(Deck.create(USER_ID, "Deck A"));
        deckRepository.save(Deck.create(USER_ID, "Deck B"));
        deckRepository.save(Deck.create(OTHER_USER_ID, "Untouched deck"));
    }

    @Test
    @DisplayName("purges every deck of the user and nothing else")
    void purgesOnlyTheUsersData() {
        service.deleteUserData(new DeleteUserDataCommand(UUID.randomUUID(), USER_ID));

        assertFalse(deckRepository.hasDecksOf(USER_ID));
        assertTrue(deckRepository.hasDecksOf(OTHER_USER_ID));
    }

    @Test
    @DisplayName("redelivery of the same eventId is a no-op (idempotent consumer)")
    void sameEventIdIsProcessedOnce() {
        UUID eventId = UUID.randomUUID();
        DeleteUserDataCommand command = new DeleteUserDataCommand(eventId, USER_ID);

        service.deleteUserData(command);
        service.deleteUserData(command);
        service.deleteUserData(command);

        assertEquals(1, deckRepository.purgeInvocations());
    }

    @Test
    @DisplayName("a different eventId is processed again")
    void differentEventIdIsProcessed() {
        service.deleteUserData(new DeleteUserDataCommand(UUID.randomUUID(), USER_ID));
        service.deleteUserData(new DeleteUserDataCommand(UUID.randomUUID(), USER_ID));

        assertEquals(2, deckRepository.purgeInvocations());
    }
}
