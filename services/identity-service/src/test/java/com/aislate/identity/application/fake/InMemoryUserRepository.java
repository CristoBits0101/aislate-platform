package com.aislate.identity.application.fake;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.aislate.identity.application.port.out.UserRepositoryPort;
import com.aislate.identity.domain.model.EmailAddress;
import com.aislate.identity.domain.model.User;
import com.aislate.identity.domain.model.UserId;

/** Pure in-memory fake of {@link UserRepositoryPort} for unit tests. */
public class InMemoryUserRepository implements UserRepositoryPort {

    private final Map<UUID, User> usersById = new HashMap<>();

    @Override
    public Optional<User> findById(UserId id) {
        return Optional.ofNullable(usersById.get(id.value()));
    }

    @Override
    public Optional<User> findByEmail(EmailAddress email) {
        return usersById.values().stream()
                .filter(user -> user.email().equals(email))
                .findFirst();
    }

    @Override
    public boolean existsByEmail(EmailAddress email) {
        return findByEmail(email).isPresent();
    }

    @Override
    public void save(User user) {
        usersById.put(user.id().value(), user);
    }

    public int count() {
        return usersById.size();
    }
}
