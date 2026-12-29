package com.example.Analitik.redis;

import lombok.RequiredArgsConstructor;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RedisCacheService {
    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisKeyFactory keys;
    private final CacheManager cacheManager;

    public void put(String key, Object value, Duration ttl) {
        if (key == null || value == null || ttl == null || ttl.isZero() || ttl.isNegative())
            throw new IllegalArgumentException("Key, value and positive TTL are required");
        redisTemplate.opsForValue().set(key, value, ttl);
    }

    public Optional<Object> get(String key) { return Optional.ofNullable(redisTemplate.opsForValue().get(key)); }
    public boolean delete(String key) { return Boolean.TRUE.equals(redisTemplate.delete(key)); }
    public boolean exists(String key) { return Boolean.TRUE.equals(redisTemplate.hasKey(key)); }
    public void invalidateDashboard(Long companyId) { delete(keys.dashboard(companyId)); evict("dashboard"); }
    public void invalidateReports(Long companyId) { evict("financialReports"); }
    public void invalidateDashboardAndReports(Long companyId) {
        invalidateDashboard(companyId);
        invalidateReports(companyId);
    }
    private void evict(String cacheName) {
        var cache = cacheManager.getCache(cacheName);
        if (cache != null) cache.clear();
    }
}
