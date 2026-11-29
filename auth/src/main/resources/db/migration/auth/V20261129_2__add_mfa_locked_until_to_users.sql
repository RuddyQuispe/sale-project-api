-- Password resets by authenticator code are refused until this instant after too many wrong codes
ALTER TABLE users
    ADD COLUMN mfa_locked_until TIMESTAMP;

-- The counter used to be per link and is now per account; old values must not count toward the new lock
UPDATE users SET reset_failed_attempts = 0;
