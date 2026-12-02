-- Single-use fallbacks for a lost authenticator app, issued once when the authenticator is confirmed
CREATE TABLE recovery_codes (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- SHA-256 (hex) of the code without dashes; the raw code is only shown to the user once
    code_hash  VARCHAR(64) NOT NULL UNIQUE,
    used_at    TIMESTAMP,
    created_at TIMESTAMP   NOT NULL
);

CREATE INDEX ix_recovery_codes_user_id ON recovery_codes (user_id);
