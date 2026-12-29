# Redis integration in Analitik

## Added classes

| Class | Responsibility |
|---|---|
| `RedisConfig` | RedisTemplate, StringRedisTemplate and Redis-backed Spring Cache configuration |
| `RedisKeyFactory` | Namespaced keys; company IDs scope dashboard/report cache keys; user identifiers are SHA-256 hashed in rate-limit/OTP keys |
| `RedisCacheService` | TTL-based cache read/write/delete and cache invalidation |
| `RedisRateLimiter` | Atomic Redis INCR + EXPIRE rate limiter |
| `RedisOtpService` | Cryptographically random six-digit OTP, TTL, attempt limit and one-time verification |
| `RedisTokenStorage` | JWT revocation storage with TTL matching token expiry |
| `CacheInvalidationService` | AFTER_COMMIT invalidation after transaction mutations |

## Connected functionality

- `FinancialReportService.generateReport` uses Redis Spring Cache. The cache key includes `companyId`, `createdAt` and `endDate`.
- Transaction create/update/delete publishes an event. Dashboard and financial-report cache namespaces are invalidated only after the database transaction commits.
- Registration is limited to 5 attempts per normalized email per hour; login is limited to 10 attempts per normalized email per 15 minutes. Counters are atomic and expire automatically.
- JWTs now include a unique `jti`. `POST /api/auth/logout` revokes the bearer token in Redis until its original expiry. The configured JWT decoder rejects revoked tokens.
- `RedisOtpService` is implemented as a service but is deliberately not exposed as an endpoint: this project does not yet have an email/SMS delivery and identity-verification flow. Do not log or expose generated OTPs in production.

## Run Redis

From the `infrastructure` directory:

```bash
docker compose up -d redis kafka
```

Configure `REDIS_HOST`, `REDIS_PORT`, and optionally `REDIS_PASSWORD` in `.env`. When the Spring application runs on the host, use `localhost`; when it runs inside the Compose network, use `redis` as the hostname. Keep Redis private in production; do not expose port 6379 to the public internet. Use authentication and a private network (and TLS where supported).

## Cache note

Company IDs are included in report keys. Current invalidation clears the named Spring Cache namespace, which is safe but broader than one company and can evict other companies' report entries too. Dashboard reads remain database-backed at present; the dashboard cache namespace and invalidation hook are prepared for a dedicated cached dashboard query layer.
