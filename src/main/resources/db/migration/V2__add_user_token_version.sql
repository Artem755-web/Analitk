-- Incrementing token_version invalidates all JWTs issued before a credential/security change.
ALTER TABLE public.users
    ADD COLUMN token_version BIGINT NOT NULL DEFAULT 0;
