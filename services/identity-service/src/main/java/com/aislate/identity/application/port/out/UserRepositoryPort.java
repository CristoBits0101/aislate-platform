package com.aislate.identity.application.port.out;

import java.util.Optional;

import com.aislate.identity.domain.model.EmailAddress;
import com.aislate.identity.domain.model.User;
import com.aislate.identity.domain.model.UserId;

/** Outbound port abstracting user aggregate persistence. */
public interface UserRepositoryPort {

    Optional<User> findById(UserId id);

    Optional<User> findByEmail(EmailAddress email);

    boolean existsByEmail(EmailAddress email);

    /** Creates or updates the aggregate. */
    void save(User user);
}
