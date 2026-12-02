-- Groups the refresh tokens of one login: rotation keeps the id, a new login gets a new one.
-- The default gives every existing token its own session
ALTER TABLE refresh_tokens
    ADD COLUMN session_id UUID NOT NULL DEFAULT gen_random_uuid();
