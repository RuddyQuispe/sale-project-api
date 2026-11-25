-- First administrator. It has no password: it defines one through POST /api/auth/password/forgot.
-- The email comes from the Flyway placeholder spring.flyway.placeholders.admin_email.
INSERT INTO users (username, email) VALUES ('admin', lower('${admin_email}'));

INSERT INTO user_roles (user_id, role)
SELECT id, 'ADMIN' FROM users WHERE username = 'admin';
