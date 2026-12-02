package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.exception.InsufficientGigCoinsException;
import com.kanto_jobs.kanto_jobs.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GigCoinLedgerService {
    private final UserRepository userRepo;
    private final MerchantRepository merchantRepo;
    private final ServiceProviderRepository spRepo;
    private final GigCoinTransactionRepository txRepo;

    @Transactional
    public int creditUser(User user, int amount, TransactionType type, String description, JobPost job, String actor) {
        int updated = (user.getGigCoins() == null ? 0 : user.getGigCoins()) + amount;
        user.setGigCoins(updated);
        userRepo.save(user);
        record(user, null, null, type, amount, updated, description, job, actor);
        return updated;
    }

    @Transactional
    public int debitUser(User user, int amount, TransactionType type, String description, JobPost job, String actor) {
        int current = user.getGigCoins() == null ? 0 : user.getGigCoins();
        if (current < amount) throw new InsufficientGigCoinsException(current, amount);
        int updated = current - amount;
        user.setGigCoins(updated);
        userRepo.save(user);
        record(user, null, null, type, -amount, updated, description, job, actor);
        return updated;
    }

    @Transactional
    public int debitMerchant(Merchant merchant, int amount, TransactionType type, String description, JobPost job, String actor) {
        int current = merchant.getGigCoinsBalance() == null ? 0 : merchant.getGigCoinsBalance();
        if (current < amount) throw new InsufficientGigCoinsException(current, amount);
        int updated = current - amount;
        merchant.setGigCoinsBalance(updated);
        merchantRepo.save(merchant);
        record(null, merchant, null, type, -amount, updated, description, job, actor);
        return updated;
    }

    @Transactional
    public int creditMerchant(Merchant merchant, int amount, TransactionType type, String description, JobPost job, String actor) {
        int updated = (merchant.getGigCoinsBalance() == null ? 0 : merchant.getGigCoinsBalance()) + amount;
        merchant.setGigCoinsBalance(updated);
        merchantRepo.save(merchant);
        record(null, merchant, null, type, amount, updated, description, job, actor);
        return updated;
    }

    @Transactional
    public int debitServiceProvider(ServiceProvider provider, int amount, TransactionType type, String description, JobPost job, String actor) {
        int current = provider.getGigCoinsBalance() == null ? 0 : provider.getGigCoinsBalance();
        if (current < amount) throw new InsufficientGigCoinsException(current, amount);
        int updated = current - amount;
        provider.setGigCoinsBalance(updated);
        spRepo.save(provider);
        record(null, null, provider, type, -amount, updated, description, job, actor);
        return updated;
    }

    @Transactional
    public int creditServiceProvider(ServiceProvider provider, int amount, TransactionType type, String description, JobPost job, String actor) {
        int updated = (provider.getGigCoinsBalance() == null ? 0 : provider.getGigCoinsBalance()) + amount;
        provider.setGigCoinsBalance(updated);
        spRepo.save(provider);
        record(null, null, provider, type, amount, updated, description, job, actor);
        return updated;
    }

    private void record(User user, Merchant merchant, ServiceProvider provider, TransactionType type,
                        int amount, int balanceAfter, String description, JobPost job, String actor) {
        txRepo.save(GigCoinTransaction.builder()
            .user(user).merchant(merchant).serviceProvider(provider)
            .type(type).amount(amount).balanceAfter(balanceAfter)
            .description(description).job(job).createdBy(actor).build());
    }
}
