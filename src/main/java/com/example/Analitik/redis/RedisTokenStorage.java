package com.example.Analitik.redis;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class RedisTokenStorage {
    private final StringRedisTemplate redis;
    private final RedisKeyFactory keys;

    public void revoke(String tokenId, Instant expiresAt) {
        if (tokenId == null || tokenId.isBlank() || expiresAt == null) throw new IllegalArgumentException("Token id and expiry are required");
        Duration ttl = Duration.between(Instant.now(), expiresAt);
        if (!ttl.isNegative() && !ttl.isZero()) redis.opsForValue().set(keys.revokedToken(tokenId), "1", ttl);
    }

    public boolean isRevoked(String tokenId) {
        return tokenId != null && Boolean.TRUE.equals(redis.hasKey(keys.revokedToken(tokenId)));
    }
}
