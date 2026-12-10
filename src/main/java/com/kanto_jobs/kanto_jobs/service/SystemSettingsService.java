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

    // shortcut: one settings row per process, so a single cached copy is safe; drop the cache if this
    // ever runs on more than one instance and settings must propagate immediately.
    private volatile SystemSettings cached;

    @Transactional
    public SystemSettings getOrCreate() {
        SystemSettings current = cached;
        if (current != null) return current;
        SystemSettings loaded = repo.findFirstByOrderByIdAsc().orElseGet(() ->
            repo.save(SystemSettings.builder().build()));
        cached = loaded;
        return loaded;
    }

    @Transactional
    public SystemSettings update(java.util.function.UnaryOperator<SystemSettings> mutator) {
        SystemSettings settings = getOrCreate();
        SystemSettings updated = mutator.apply(settings);
        try {
            validate(updated);
        } catch (RuntimeException e) {
            cached = null; // mutator already changed the cached entity; reload from DB next read
            throw e;
        }
        SystemSettings saved = repo.save(updated);
        cached = saved;
        return saved;
    }

    public void validate(SystemSettings settings) {
        if (settings.getTricycleScreeningUnlockCost() == null || settings.getTricycleScreeningUnlockCost() < 10) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "Tricycle screening fee must be at least 10 GigCoins");
        }
        if (settings.getGcashGigCoinsPerPhp() == null || settings.getGcashGigCoinsPerPhp() < 1
            || settings.getGcashGigCoinsPerPhp() > 1000
            || settings.getNewAccountFreeGigCoins() == null || settings.getNewAccountFreeGigCoins() < 0 || settings.getNewAccountFreeGigCoins() > 1000
            || settings.getStandardGigPostCost() == null || settings.getStandardGigPostCost() < 0 || settings.getStandardGigPostCost() > 100
            || settings.getStandardScreeningUnlockCost() == null || settings.getStandardScreeningUnlockCost() < 0
            || settings.getStandardScreeningUnlockCost() > 1000
            || settings.getMinGigRate() == null || settings.getMinGigRate() < 1 || settings.getMinGigRate() > 1000000) {
            throw new IllegalArgumentException("Invalid GigCoin settings");
        }
    }

    public int getNewAccountFreeGigCoins() { return getOrCreate().getNewAccountFreeGigCoins(); }
    public int getGcashGigCoinsPerPhp() { return getOrCreate().getGcashGigCoinsPerPhp(); }
    public int getStandardGigPostCost() { return getOrCreate().getStandardGigPostCost(); }
    public int getStandardScreeningUnlockCost() { return getOrCreate().getStandardScreeningUnlockCost(); }
    public boolean isTricycleEnabled() { return Boolean.TRUE.equals(getOrCreate().getTricycleEnabled()); }
    public int getTricycleScreeningUnlockCost() { return getOrCreate().getTricycleScreeningUnlockCost(); }
    public int getTricycleDispatchMinutes() { return getOrCreate().getTricycleDispatchMinutes(); }
    public double getTricycleMaxRadiusKm() { return getOrCreate().getTricycleMaxRadiusKm(); }
    public int getMinGigRate() { return getOrCreate().getMinGigRate(); }
    public boolean isMerchantsEnabled() { return Boolean.TRUE.equals(getOrCreate().getMerchantsEnabled()); }
    public boolean isServicesEnabled() { return Boolean.TRUE.equals(getOrCreate().getServicesEnabled()); }
    public boolean isPropertiesEnabled() { return Boolean.TRUE.equals(getOrCreate().getPropertiesEnabled()); }
}
