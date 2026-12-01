# Password recovery with email + TOTP (MFA)
Branch: `feat/password-recovery` (stacked on `feature/auth-module`, PR #1) · Delivery: ask-on-risk · Runner: `./gradlew test` (JUnit 5, Testcontainers PostgreSQL)
Rules: no commit without user confirmation + Gentle AI review first; standard Spring layers (controller, spec, service, repository, entity, dto, mapper, exception, config); entities without logic; MapStruct; `@RequiredArgsConstructor`.

## Specs
- S1 "forgot, pero quisiera que se pueda validar por google autenticator" → option A: email link + TOTP code.
- S2 "podemos aplicar una patron template para TOPT ya que se puede hacer por google autenticator o microsoft autejnticator u otro" → all authenticator apps share RFC 6238 + `otpauth://` URI; variation is the MFA method → Strategy: `spec/MfaMethod` with `TotpMfaMethod` (agreed).
- S3 "envio de correos se pueda crear un modulo aparte" → new Gradle/Modulith module `notification` with a generic `NotificationService.sendEmail(to, subject, body)`; `auth` depends on it; async sending.
- S4 `POST /api/auth/forgot-password {email}` → always `202`; if the user exists and is enabled, invalidates previous unused tokens, creates a single-use token (stored as SHA-256), emails a link `<reset-url>?token=...`.
- S5 `POST /api/auth/verify-reset-token {token}` → validates the token; returns whether the user already has TOTP. If not, creates a pending TOTP secret and returns `otpauth://` URI so React renders the QR (first password / no MFA yet).
- S6 `POST /api/auth/reset-password {token, newPassword, totpCode | recoveryCode}` → token valid + TOTP (or recovery code) valid → sets password, marks token used, confirms pending TOTP enrollment, revokes all refresh tokens; `204`. First enrollment returns the recovery codes once (`200`).
- S7 TOTP per RFC 6238: HMAC-SHA1, 30 s step, 6 digits, ±1 step window, a used step cannot be reused. Secret stored encrypted (AES-GCM, key from config), never hashed.
- S8 Recovery codes: 10 single-use codes, stored hashed, usable instead of the TOTP code.
- S9 Errors: RFC 9457 + `code` (`AuthErrorCode`), e.g. `AUTH_INVALID_RESET_TOKEN`, `AUTH_INVALID_MFA_CODE`.

## Tasks
- [x] T1 S3 notification module (`NotificationService`, Spring Mail, `@Async`) + test — inline — commit 5c882ff
- [x] T2 S4,S9 password reset tokens table + `forgot-password` endpoint + tests — inline (Risk: item 2)
- [ ] T3 S2,S7 `MfaMethod` strategy + `TotpMfaMethod` (RFC 6238 test vectors) + encrypted secret storage — inline (Risk: item 2)
- [ ] T4 S5,S6,S9 `verify-reset-token` + `reset-password` with TOTP enrollment/verification + session revocation + tests — inline (Risk: item 2)
- [ ] T5 S8 recovery codes + tests — inline (Risk: item 2)

## Log
- L1 (2026-11-25) "forgot, pero quisiera que se pueda validar por google autenticator, es posible?"
- L2 "opcion a2, pero podemos aplicar una patron template para TOPT ya que se puede hacer por google autenticator o microsoft autejnticator u otro, para generar MFA asi tambien no se si esto de envio de correos se pueda crear un modulo aparte como utilitarios o alg asi" → Strategy instead of Template Method; module `notification` instead of `utils`.
- L3 "si procede" → plan created.
- L4 "bien, los path deberian tener uniformidad con los demas, es decir que no cambie bruscamente" → one kebab-case action per path under /api/auth: forgot-password, verify-reset-token, reset-password.
- L5 T1 evidence: RED = compile errors (missing NotificationProperties/EmailNotificationService); GREEN = `:notification:test` 2/2.
- L6 T2 evidence: RED = `ForgotPasswordTest` 6/6 failing (no table/endpoint); GREEN = `./gradlew test` all green (ForgotPassword 6, LoginAndRefresh 11, notification 2, contextLoads 1). Decisions: previous unused links are deleted (only the latest link is valid); emails matched lowercase; link TTL `app.auth.password-reset-token-ttl` 30m, URL `app.auth.password-reset-url`; `AUTH_INVALID_RESET_TOKEN` deferred to T4 where it is first thrown; no `purpose` column (invite flow not requested).
- L7 T2 review (lineage review-a33665c78ea78444): approved with advisory findings, acknowledged. User: "si" to fix 1-3 before commit. Fixed: simultaneous requests left several valid links (RED: 8 parallel requests → 7 rows; GREEN: 1 row via PESSIMISTIC_WRITE on `findByEmail`); `AuthProperties` validated at startup; test readability. False positives: rollback on mail failure (sendEmail is @Async and swallows MailException), user cleanup (refresh_tokens cascade). Deferred: rate limiting / timing (with security config), token in query string (React `Referrer-Policy: no-referrer`), stored-email normalization (user creation), logging, purge of old tokens.
