package com.aislate.billing.testsupport;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.dao.OptimisticLockingFailureException;

import com.aislate.billing.command.domain.QuotaAccount;
import com.aislate.billing.command.persistence.QuotaAccountRepository;

/**
 * In-memory fake. Can be told to fail the next N saves with an optimistic
 * lock conflict to exercise the retry policy.
 */
public class InMemoryQuotaAccounts implements QuotaAccountRepository {

    private final Map<UUID, QuotaAccount> byUserId = new ConcurrentHashMap<>();
    private int savesToFailWithOptimisticLock;
    private int saveAttempts;

    @Override
    public Optional<QuotaAccount> findByUserId(UUID userId) {
        return Optional.ofNullable(byUserId.get(userId));
    }

    @Override
    public QuotaAccount save(QuotaAccount account) {
        saveAttempts++;
        if (savesToFailWithOptimisticLock > 0) {
            savesToFailWithOptimisticLock--;
            throw new OptimisticLockingFailureException("simulated concurrent update");
        }
        byUserId.put(account.userId(), account);
        return account;
    }

    @Override
    public void deleteByUserId(UUID userId) {
        byUserId.remove(userId);
    }

    public void failNextSavesWithOptimisticLock(int times) {
        this.savesToFailWithOptimisticLock = times;
    }

    public int saveAttempts() {
        return saveAttempts;
    }

    public int count() {
        return byUserId.size();
    }
}
