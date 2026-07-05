package com.aislate.identity.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aislate.identity.application.exception.InvalidCredentialsException;
import com.aislate.identity.application.port.in.AuthenticateUserUseCase;
import com.aislate.identity.application.port.in.TokenPair;
import com.aislate.identity.application.port.out.PasswordHasherPort;
import com.aislate.identity.application.port.out.UserRepositoryPort;
import com.aislate.identity.domain.exception.DomainException;
import com.aislate.identity.domain.model.EmailAddress;
import com.aislate.identity.domain.model.User;

/**
 * Authenticates a user with email and password.
 *
 * <p>Every failure path raises the same {@link InvalidCredentialsException}
 * so responses do not reveal whether an email address is registered.</p>
 */
@Service
@Transactional
public class AuthenticateUserService implements AuthenticateUserUseCase {

    private final UserRepositoryPort userRepository;
    private final PasswordHasherPort passwordHasher;
    private final TokenPairFactory tokenPairFactory;

    public AuthenticateUserService(
            UserRepositoryPort userRepository,
            PasswordHasherPort passwordHasher,
            TokenPairFactory tokenPairFactory) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.tokenPairFactory = tokenPairFactory;
    }

    @Override
    public TokenPair authenticate(AuthenticateUserCommand command) {
        EmailAddress email = parseEmail(command.email());
        User user = userRepository.findByEmail(email)
                .orElseThrow(InvalidCredentialsException::new);
        if (!passwordHasher.matches(command.rawPassword(), user.password())) {
            throw new InvalidCredentialsException();
        }
        if (!user.isActive()) {
            throw new InvalidCredentialsException();
        }
        return tokenPairFactory.issueFor(user);
    }

    private EmailAddress parseEmail(String raw) {
        try {
            return EmailAddress.of(raw);
        } catch (DomainException e) {
            // A malformed email can never match an account
            throw new InvalidCredentialsException();
        }
    }
}
