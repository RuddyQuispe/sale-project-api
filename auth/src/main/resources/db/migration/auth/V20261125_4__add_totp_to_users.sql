-- A user has at most one authenticator app, so its secret lives on the user row.
ALTER TABLE users
    -- Secret encrypted with AES-GCM; never hashed, because codes are computed from it
    ADD COLUMN totp_secret_ciphertext VARCHAR(255),
    -- NULL while the user has scanned the QR code but not yet typed a first valid code
    ADD COLUMN totp_confirmed_at      TIMESTAMP,
    -- Step of the last accepted code, so a code cannot be used twice
    ADD COLUMN totp_last_used_step    BIGINT;
