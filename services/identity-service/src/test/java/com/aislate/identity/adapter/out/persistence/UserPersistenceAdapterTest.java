package com.aislate.identity.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.aislate.identity.domain.model.EmailAddress;
import com.aislate.identity.domain.model.HashedPassword;
import com.aislate.identity.domain.model.User;
import com.aislate.identity.domain.model.UserId;
import com.aislate.identity.domain.model.UserStatus;
import com.aislate.identity.domain.model.DeletionReason;

/**
 * Slice test of the persistence adapter against in-memory H2.
 *
 * <p>Verifies the JPA-to-domain mapping round trip and that optimistic
 * locking versions advance on update. No Docker required.</p>
 */
@DataJpaTest
@Import(UserPersistenceAdapter.class)
class UserPersistenceAdapterTest {

    private static final Instant REGISTERED_AT = Instant.parse("2026-07-04T10:00:00Z");

    @Autowired
    private UserPersistenceAdapter adapter;

    @Autowired
    private TestEntityManager entityManager;

    private User newUser(String email) {
        User user = User.register(
                UserId.newId(),
                EmailAddress.of(email),
                HashedPassword.of("$2a$10$fakehash"),
                REGISTERED_AT);
        user.pullDomainEvents();
        return user;
    }

    @Test
    void savesAndReloadsTheAggregateByEmail() {
        User user = newUser("jane@example.com");
        adapter.save(user);
        entityManager.flush();
        entityManager.clear();

        assertThat(adapter.findByEmail(EmailAddress.of("jane@example.com")))
                .hasValueSatisfying(found -> {
                    assertThat(found.id()).isEqualTo(user.id());
                    assertThat(found.email().value()).isEqualTo("jane@example.com");
                    assertThat(found.password().value()).isEqualTo("$2a$10$fakehash");
                    assertThat(found.status()).isEqualTo(UserStatus.ACTIVE);
                    assertThat(found.roles()).containsExactly(User.DEFAULT_ROLE);
                    assertThat(found.registeredAt()).isEqualTo(REGISTERED_AT);
                });
    }

    @Test
    void existsByEmailReflectsPersistedState() {
        assertThat(adapter.existsByEmail(EmailAddress.of("ghost@example.com"))).isFalse();

        adapter.save(newUser("jane@example.com"));
        entityManager.flush();

        assertThat(adapter.existsByEmail(EmailAddress.of("jane@example.com"))).isTrue();
    }

    @Test
    void updatePersistsNewStateAndIncrementsOptimisticLockVersion() {
        User user = newUser("jane@example.com");
        adapter.save(user);
        entityManager.flush();
        long initialVersion = entityManager
                .find(UserJpaEntity.class, user.id().value())
                .getVersion();

        User loaded = adapter.findById(user.id()).orElseThrow();
        loaded.markForDeletion(DeletionReason.USER_REQUEST, REGISTERED_AT.plusSeconds(60));
        loaded.pullDomainEvents();
        adapter.save(loaded);
        entityManager.flush();
        entityManager.clear();

        UserJpaEntity reloaded = entityManager.find(UserJpaEntity.class, user.id().value());
        assertThat(reloaded.getStatus()).isEqualTo(UserStatus.PENDING_DELETION);
        assertThat(reloaded.getVersion()).isGreaterThan(initialVersion);
    }

    @Test
    void findByIdReturnsEmptyForUnknownUser() {
        assertThat(adapter.findById(UserId.newId())).isEmpty();
    }
}
