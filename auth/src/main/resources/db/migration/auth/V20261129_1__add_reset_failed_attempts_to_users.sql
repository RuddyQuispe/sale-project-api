-- Wrong authenticator codes typed with the current reset link; the link is invalidated after a few of them
ALTER TABLE users
    ADD COLUMN reset_failed_attempts INT NOT NULL DEFAULT 0;
