package com.example.Analitik.redis;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
@RequiredArgsConstructor
public class CacheInvalidationService {
    private final RedisCacheService cacheService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTransactionChanged(TransactionChangedEvent event) {
        invalidateDashboardAndReports(event.companyId());
    }

    public void invalidateDashboard(Long companyId) { cacheService.invalidateDashboard(companyId); }
    public void invalidateReports(Long companyId) { cacheService.invalidateReports(companyId); }
    public void invalidateDashboardAndReports(Long companyId) { cacheService.invalidateDashboardAndReports(companyId); }

    public record TransactionChangedEvent(Long companyId) { }
}
