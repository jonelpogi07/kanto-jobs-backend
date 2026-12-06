package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.domain.SystemSettings;
import com.kanto_jobs.kanto_jobs.repository.SystemSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SystemSettingsService {
    private final SystemSettingsRepository repo;

    @Transactional
    public SystemSettings getOrCreate() {
        return repo.findFirstByOrderByIdAsc().orElseGet(() ->
            repo.save(SystemSettings.builder().build()));
    }

    @Transactional
    public SystemSettings update(java.util.function.UnaryOperator<SystemSettings> mutator) {
        SystemSettings settings = getOrCreate();
        SystemSettings updated = mutator.apply(settings);
        validate(updated);
        return repo.save(updated);
    }

    public void validate(SystemSettings settings) {
        if (settings.getNewAccountFreeGigCoins() == null || settings.getNewAccountFreeGigCoins() < 0 || settings.getNewAccountFreeGigCoins() > 1000
            || settings.getStandardGigPostCost() == null || settings.getStandardGigPostCost() < 0 || settings.getStandardGigPostCost() > 100
            || settings.getStandardScreeningUnlockCost() == null || settings.getStandardScreeningUnlockCost() < 0
            || settings.getStandardScreeningUnlockCost() > 1000
            || settings.getMinGigRate() == null || settings.getMinGigRate() < 1 || settings.getMinGigRate() > 1000000) {
            throw new IllegalArgumentException("Invalid GigCoin settings");
        }
    }

    public int getNewAccountFreeGigCoins() { return getOrCreate().getNewAccountFreeGigCoins(); }
    public int getStandardGigPostCost() { return getOrCreate().getStandardGigPostCost(); }
    public int getStandardScreeningUnlockCost() { return getOrCreate().getStandardScreeningUnlockCost(); }
    public int getMinGigRate() { return getOrCreate().getMinGigRate(); }
    public boolean isMerchantsEnabled() { return Boolean.TRUE.equals(getOrCreate().getMerchantsEnabled()); }
    public boolean isServicesEnabled() { return Boolean.TRUE.equals(getOrCreate().getServicesEnabled()); }
}
