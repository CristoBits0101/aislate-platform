package com.aislate.identity.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.identity.application.port.in.RegisterUserUseCase;
import com.aislate.identity.application.port.out.ClockPort;
import com.aislate.identity.application.port.out.OutboxPort;
import com.aislate.identity.application.port.out.PasswordHasherPort;
import com.aislate.identity.application.port.out.UserRepositoryPort;
import com.aislate.identity.domain.exception.EmailAlreadyRegisteredException;
import com.aislate.identity.domain.model.EmailAddress;
import com.aislate.identity.domain.model.HashedPassword;
import com.aislate.identity.domain.model.User;
import com.aislate.identity.domain.model.UserId;
import com.aislate.identity.domain.policy.PasswordPolicy;

/**
 * Registers a new user account.
 *
 * <p>The aggregate and its {@code user.registered.v1} event are persisted in
 * the same transaction thanks to the transactional outbox, so no event is
 * ever emitted for a registration that rolled back.</p>
 */
@Service
@Transactional
public class RegisterUserService implements RegisterUserUseCase {

    private final UserRepositoryPort userRepository;
    private final PasswordHasherPort passwordHasher;
    private final OutboxPort outbox;
    private final ClockPort clock;
    private final PasswordPolicy passwordPolicy;

    public RegisterUserService(
            UserRepositoryPort userRepository,
            PasswordHasherPort passwordHasher,
            OutboxPort outbox,
            ClockPort clock,
            PasswordPolicy passwordPolicy) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.outbox = outbox;
        this.clock = clock;
        this.passwordPolicy = passwordPolicy;
    }

    @Override
    public RegisterUserResult register(RegisterUserCommand command) {
        passwordPolicy.ensureCompliant(command.rawPassword());
        EmailAddress email = EmailAddress.of(command.email());
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException(email.value());
        }
        HashedPassword password = passwordHasher.hash(command.rawPassword());
        User user = User.register(UserId.newId(), email, password, clock.now());
        userRepository.save(user);
        user.pullDomainEvents().forEach(outbox::append);
        return new RegisterUserResult(
                user.id().value(),
                user.email().value(),
                user.status().name(),
                user.registeredAt());
    }
}
