# Security phase
Branch: `feat/security` (stacked on `feat/inventory-orders`) · Delivery: ask-on-risk · Runner: `./gradlew test` (JUnit 5, Testcontainers PostgreSQL)
Rules: no commit without user confirmation; Gentle AI review at most once or twice per phase; standard Spring layers; `this.` for own members; English artifacts.

## Specs
- S1 "SecurityFilterChain/JWT validation" (security module) → every request needs `Authorization: Bearer <access token>` except `POST /api/auth/{login,refresh,forgot-password,verify-reset-token,reset-password}`, `GET /actuator/health` and `/error`. The token must be signed with the HS256 key, have `typ` `at+jwt`, the configured `iss` and `aud`, and not be expired; otherwise `401`. Stateless, no CSRF (the access token travels in a header; the refresh cookie is `SameSite=Strict` with path `/api/auth`). Replaces Spring Boot's default security (HTTP Basic with a generated password), which today blocks every endpoint.
- S2 CORS for the Angular client: allowed origins from configuration, credentials allowed (refresh cookie).
- S3 Logout (auth module): `POST /api/auth/logout` revokes the refresh token of the cookie and clears it; `204`, idempotent.
- S4 Rate limiting (security module) on the public auth endpoints → `429` with `Retry-After`.
- S5 User: "no, suficiente con logueado" → no roles: any authenticated user may call every endpoint.

## Tasks
- [x] T1 S1,S5 filter chain + JWT decoder/validators + tests — inline (Risk: item 2, security)
- [ ] T2 S2 CORS — inline (Risk: item 2)
- [ ] T3 S3 logout — inline (Risk: item 2)
- [ ] T4 S4 rate limiting — inline (Risk: item 2)

## Log
- L1 (2026-12-01) "bien, cre quetodo eso va en security, pero antes, vayamos haciendo los demas cu, al ultimo haremos securyt" (security work deferred to the end of the project).
- L2 (2026-12-01) User: "vamos con la planificacion de la fase se csecurity" → plan T1-T4 presented. Found: no `SecurityFilterChain` exists, so Boot's default security (HTTP Basic + CSRF) protects everything and the auth tests bypass it with `addFilters = false`. User: "no, suficiente con logueado, quiero que vanaces con t1".
- L3 Spring Security 7.2: `JwtValidators.createAtJwtValidator()` requires a `client_id` claim (RFC 9068) that our tokens do not carry → explicit validators: `JwtTimestampValidator`, `JwtIssuerValidator`, `JwtAudienceValidator`, `JwtTypeValidator("at+jwt", "application/at+jwt")`.
- L4 (2026-12-01) RED: ApiSecurityTest 4/10 failing (login token not accepted, public auth endpoints blocked by Boot's HTTP Basic); the 6 rejection cases already passed under Boot's default and stay as guards. GREEN: `WebSecurityConfiguration` (filter chain + `JwtDecoder`). Spring Security 7 adds RFC 9728 `resource_metadata` to `WWW-Authenticate`, so the test checks the `Bearer` prefix. `/actuator/health` answers 503 in tests (no SMTP for the mail health check), so the root test asserts "not 401". Auth tests no longer use `addFilters = false`: they run through the real chain. Mutation: without `JwtTypeValidator`, `jwtThatIsNotAnAccessTokenIsRejected` fails. Full suite 89/89.
