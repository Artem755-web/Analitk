# Flyway recovery notes

This archive preserves the applied migration history reported for the existing PostgreSQL database:

- V1: `Existing Analitik schema` (BASELINE in the existing database)
- V2: `add user token version` — restored from the reviewed source; checksum verified as `-467028354`
- V3: `add login abuse protection` — restored from the reviewed source; checksum verified as `-1041588685`
- V4: `add other category type` — moved out of V2 to avoid colliding with the already-applied V2/V3 history

The `User` entity now maps `token_version`, `failed_login_attempts`, and `locked_until`, which are present in the supplied database schema.

IMPORTANT: Do not run `flyway clean`, delete `flyway_schema_history`, or run `flyway repair` as part of this recovery. Back up PostgreSQL before starting the app. V4 is a new migration and will alter `categories` and insert default OTHER categories when the application starts against the existing database. Review/backup before allowing migrations to run.

Build/tests were not run in this environment; this archive must still be compiled and tested locally before production use.
