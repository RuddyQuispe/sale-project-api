# Auth module — Phase A (public endpoints)
Branch: `feature/auth-module` · Delivery: ask-on-risk · Runner: `./gradlew test` (JUnit 5, Testcontainers PostgreSQL)

## Specs
- S1 Infrastructure: "nuestra conexion de bd sera por postgresql y crearemos el motor de postgres pore docker compose". `compose.yaml` with PostgreSQL + Mailpit; `spring-boot-docker-compose` (developmentOnly).
- S2 Flyway: each module owns its scripts in `<module>/src/main/resources/db/migration/<module>`; one `spring.flyway.locations` list; timestamp versions (`V20261125_1__...`); `ddl-auto: validate`.
- S3 Security: "no avancemos sobre la seguridad todavia, pero en security implementemos la generacion del jwt para el login". "todavia no agreguemos reglas de sguridad ni conf". Only `JwtTokenService` (HMAC JwtEncoder); `PasswordEncoder` lives in auth; no `SecurityFilterChain`.
- S4 Entities: "en las entidades definamos los objetos de UserEntity y manejemos dto UserDto". `UserDto` never carries the password hash.
- S5 Approach: "segun normas RFC" → option A: own endpoints aligned to applicable RFCs (6749 §5.1 token response + `Cache-Control: no-store`, 9068 JWT access token, 6265 cookie, 9457 problem details, 9110 status codes). Consumer: React SPA.
- S6 `POST /api/auth/login` → `access_token`, `token_type`, `expires_in`, `user` (UserDto); refresh token in `HttpOnly; Secure; SameSite=Strict` cookie.
- S7 `POST /api/auth/refresh` → reads cookie, rotates refresh token (reuse of a revoked token revokes the whole family of the user), returns same body as login.
- S8 `POST /api/auth/password/forgot` → always 202; sends email with single-use token if the user exists.
- S9 `POST /api/auth/password/reset` → sets password, marks token used, revokes all refresh tokens; 204. Serves both RESET and (Phase B) INVITE purposes.
- S10 "los creara un administrador y los usuarios restautraran su contraseña": no self-registration; first admin seeded by migration without password, email via Flyway placeholder.

## Tasks
- [x] T1 S1,S2 infra: compose, Flyway, yaml, Testcontainers test setup — inline
- [x] T2 S3 security: JwtTokenService + PasswordEncoder + test — inline (Risk: item 2)
- [x] T3 S4,S6,S7,S10 auth: entities, migrations, login, refresh + tests — inline (Risk: item 2, 4)
- [ ] T4 S8,S9 auth: forgot/reset + mail + tests — inline (Risk: item 2)

## Log
- L1 (2026-11-24) "bien ahora necesitamos crear nuestro endpont de authenticar en el modulo de @auth/ , plainifiquemos , nuestra conexion de bd sera por postgresql y crearemos el motor de postgres pore docker compose"
- L2 Scope reduced for React SPA: `/me` dropped (login/refresh return UserDto); `password/change` pending decision. Phase B: logout, POST /users (admin).
- L3 (2026-11-25) "procede cno F1" → Phase A, approach A.
- L4 Decision: roles stored as `@ElementCollection` (`user_roles(user_id, role)`) instead of a `roles` catalog table; enum enforced by CHECK. Tests bypass Boot's default security filter (`addFilters = false`) until the security step.
- L5 Finding: Spring Security 7 default JwtDecoder validator only accepts `typ: JWT`; the security step must configure `JwtTypeValidator("at+jwt")`.
- L6 (2026-11-25) "moncione que no vamos a implementar nada de seguridad excepto la generacion de jwt, eso sera mas adelante" → PasswordEncoder moved from security to auth (AuthConfiguration).
- L7 T3 evidence: RED = compile errors (missing entity/repository); GREEN = `./gradlew test` 15/15 (LoginAndRefreshTest 11, JwtTokenServiceTest 3, contextLoads 1).
