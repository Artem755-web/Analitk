-- Account-level backoff complements the IP-based request limiter.
ALTER TABLE public.users
    ADD COLUMN failed_login_attempts INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN locked_until TIMESTAMP(6) WITHOUT TIME ZONE;

ALTER TABLE public.users
    ADD CONSTRAINT users_failed_login_attempts_nonnegative
    CHECK (failed_login_attempts >= 0);
