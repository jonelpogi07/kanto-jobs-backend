package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.repository.MerchantOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Consumer;

/** The three order timers: 1h merchant reply, 2h rider hire, 24h auto-complete. Each order runs in its own transaction. */
@Service
@RequiredArgsConstructor
@Slf4j
public class MerchantOrderTimeoutService {
    private final MerchantOrderRepository orderRepo;
    private final MerchantOrderService orders;

    @Scheduled(fixedDelay = 60_000)
    public void run() {
        LocalDateTime now = ManilaTime.now();
        each(orderRepo.findMerchantOverdueIds(now), orders::expireIfMerchantSilent, "merchant timeout");
        each(orderRepo.findRiderOverdueIds(now), orders::expireIfNoRiderHired, "rider timeout");
        each(orderRepo.findDeliveryOverdueIds(now.minusHours(24)), orders::autoCompleteIfStale, "delivery auto-complete");
    }

    private void each(List<Long> ids, Consumer<Long> action, String what) {
        for (Long id : ids) {
            try {
                action.accept(id);
            } catch (Exception e) {
                log.error("Merchant order {} failed: {}", id, what, e);
            }
        }
    }
}
