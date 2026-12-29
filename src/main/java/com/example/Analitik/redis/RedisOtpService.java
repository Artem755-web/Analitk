package com.example.Analitik.redis;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RedisOtpService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final StringRedisTemplate redis;
    private final RedisKeyFactory keys;

    public String create(String purpose, String identity, Duration ttl) {
        validate(purpose, identity, ttl);
        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        String key = keys.otp(purpose, identity);
        redis.opsForValue().set(key, code, ttl);
        redis.delete(keys.otpAttempts(purpose, identity));
        return code; // Caller must deliver it through a verified delivery channel; never log it.
    }

    public boolean verify(String purpose, String identity, String suppliedCode, int maxAttempts) {
        if (maxAttempts < 1) throw new IllegalArgumentException("maxAttempts must be positive");
        String otpKey = keys.otp(purpose, identity);
        String attemptsKey = keys.otpAttempts(purpose, identity);
        Long attempts = redis.opsForValue().increment(attemptsKey);
        if (attempts != null && attempts == 1L) redis.expire(attemptsKey, Duration.ofMinutes(10));
        if (attempts == null || attempts > maxAttempts) { redis.delete(otpKey); return false; }
        String expected = redis.opsForValue().get(otpKey);
        if (expected == null || suppliedCode == null) return false;
        boolean matches = MessageDigest.isEqual(expected.getBytes(), suppliedCode.getBytes());
        if (matches) { redis.delete(otpKey); redis.delete(attemptsKey); }
        return matches;
    }

    public void invalidate(String purpose, String identity) {
        redis.delete(keys.otp(purpose, identity));
        redis.delete(keys.otpAttempts(purpose, identity));
    }

    private void validate(String purpose, String identity, Duration ttl) {
        if (purpose == null || purpose.isBlank() || identity == null || identity.isBlank() || ttl == null || ttl.isNegative() || ttl.isZero())
            throw new IllegalArgumentException("Purpose, identity and positive TTL are required");
    }
}
