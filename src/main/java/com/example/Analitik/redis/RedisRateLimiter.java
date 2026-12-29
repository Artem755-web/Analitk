package com.example.Analitik.redis;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RedisRateLimiter {
    private static final DefaultRedisScript<Long> SCRIPT = new DefaultRedisScript<>(
            "local n = redis.call('INCR', KEYS[1]); " +
            "if n == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]); end; " +
            "return n;", Long.class);
    private final StringRedisTemplate redis;
    private final RedisKeyFactory keys;

    public boolean isAllowed(String scope, String identity, long limit, Duration window) {
        if (limit < 1 || window == null || window.isZero() || window.isNegative())
            throw new IllegalArgumentException("Rate limit and positive window are required");
        Long count = redis.execute(SCRIPT, List.of(keys.rateLimit(scope, identity)), String.valueOf(Math.max(1L, window.toSeconds())));
        return count != null && count <= limit;
    }
}
