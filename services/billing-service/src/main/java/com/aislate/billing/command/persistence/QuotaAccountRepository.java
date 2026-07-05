package com.aislate.billing.command.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.aislate.billing.command.domain.QuotaAccount;

/**
 * Deliberately narrow repository contract (extends the {@link Repository}
 * marker instead of JpaRepository) so unit tests can provide trivial
 * in-memory fakes.
 */
public interface QuotaAccountRepository extends Repository<QuotaAccount, UUID> {

    Optional<QuotaAccount> findByUserId(UUID userId);

    QuotaAccount save(QuotaAccount account);

    void deleteByUserId(UUID userId);
}
