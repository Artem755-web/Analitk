package com.example.Analitik.redis;

import org.springframework.stereotype.Component;
import java.util.Objects;

@Component
public class RedisKeyFactory {
    private static final String PREFIX = "analitik:";

    public String dashboard(Long companyId) { return PREFIX + "dashboard:company:" + required(companyId); }
    public String report(Long companyId, String periodKey) { return PREFIX + "reports:company:" + required(companyId) + ":" + safe(periodKey); }
    public String rateLimit(String scope, String identity) { return PREFIX + "rate:" + safe(scope) + ":" + digest(identity); }
    public String otp(String purpose, String identity) { return PREFIX + "otp:" + safe(purpose) + ":" + digest(identity); }
    public String otpAttempts(String purpose, String identity) { return otp(purpose, identity) + ":attempts"; }
    public String revokedToken(String jti) { return PREFIX + "jwt:revoked:" + safe(jti); }

    private String required(Long id) { return Objects.requireNonNull(id, "companyId is required").toString(); }
    private String digest(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Identity is required");
        try {
            byte[] hash = java.security.MessageDigest.getInstance("SHA-256").digest(value.trim().toLowerCase().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hash);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
    private String safe(String value) {
        if (value == null || value.isBlank() || value.contains(" ")) throw new IllegalArgumentException("Invalid Redis key segment");
        return value.replace(":", "_");
    }
}
