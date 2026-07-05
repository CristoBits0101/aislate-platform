package com.aislate.identity.adapter.out.persistence;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.aislate.identity.application.port.out.UserRepositoryPort;
import com.aislate.identity.domain.model.EmailAddress;
import com.aislate.identity.domain.model.HashedPassword;
import com.aislate.identity.domain.model.User;
import com.aislate.identity.domain.model.UserId;

/**
 * Persistence adapter implementing {@link UserRepositoryPort}.
 *
 * <p>Maps between the pure {@link User} aggregate and {@link UserJpaEntity}.
 * On update the managed entity is mutated in place so Hibernate's optimistic
 * locking version is preserved.</p>
 */
@Component
public class UserPersistenceAdapter implements UserRepositoryPort {

    private static final String ROLE_SEPARATOR = ",";

    private final SpringDataUserRepository repository;

    public UserPersistenceAdapter(SpringDataUserRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<User> findById(UserId id) {
        return repository.findById(id.value()).map(this::toDomain);
    }

    @Override
    public Optional<User> findByEmail(EmailAddress email) {
        return repository.findByEmail(email.value()).map(this::toDomain);
    }

    @Override
    public boolean existsByEmail(EmailAddress email) {
        return repository.existsByEmail(email.value());
    }

    @Override
    public void save(User user) {
        UserJpaEntity entity = repository.findById(user.id().value())
                .map(existing -> copyState(user, existing))
                .orElseGet(() -> newEntity(user));
        repository.save(entity);
    }

    private UserJpaEntity newEntity(User user) {
        return new UserJpaEntity(
                user.id().value(),
                user.email().value(),
                user.password().value(),
                user.status(),
                joinRoles(user.roles()),
                user.registeredAt());
    }

    private UserJpaEntity copyState(User user, UserJpaEntity entity) {
        entity.setEmail(user.email().value());
        entity.setPasswordHash(user.password().value());
        entity.setStatus(user.status());
        entity.setRoles(joinRoles(user.roles()));
        return entity;
    }

    private User toDomain(UserJpaEntity entity) {
        return User.reconstitute(
                new UserId(entity.getId()),
                EmailAddress.of(entity.getEmail()),
                HashedPassword.of(entity.getPasswordHash()),
                entity.getStatus(),
                splitRoles(entity.getRoles()),
                entity.getRegisteredAt());
    }

    private String joinRoles(Set<String> roles) {
        return roles.stream().sorted().collect(Collectors.joining(ROLE_SEPARATOR));
    }

    private Set<String> splitRoles(String roles) {
        return Arrays.stream(roles.split(ROLE_SEPARATOR))
                .map(String::trim)
                .filter(role -> !role.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }
}
