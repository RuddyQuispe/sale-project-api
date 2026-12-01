-- A user has at most one valid reset link, so it lives on the user row.
ALTER TABLE users
    -- SHA-256 (hex) of the latest emailed reset token, valid until reset_token_expires_at. A new request overwrites it
    ADD COLUMN reset_token_hash       VARCHAR(64) UNIQUE,
    ADD COLUMN reset_token_expires_at TIMESTAMP;
