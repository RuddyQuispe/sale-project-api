# sale-project-api

Spring Boot 4 modulith (Java 25) for a small sales system: login with a second factor, products and stock, and
orders that reduce the stock. It is consumed by the Angular client `sale-project-web`.

| Module | What it does |
|--------|--------------|
| `security` | Filter chain, JWT validation, CORS, rate limit on the public auth endpoints, TOTP |
| `notification` | Sends emails |
| `auth` | Login, refresh, logout, password recovery with an authenticator app |
| `inventory` | Products and stock entries |
| `order` | Orders; the stock is reduced through a synchronous event, in the same transaction |

## Run in development

Requirements: Java 25 and Docker.

1. Start PostgreSQL, Mailpit and Jaeger:

   ```bash
   docker compose up -d
   ```

2. Start the API on http://localhost:8080 with the `dev` profile:

   ```bash
   ./gradlew bootRun
   ```

   From an IDE, set the active profile to `dev` and the working directory to this folder, so `.env` is found.

`application-dev.yaml` has public fallbacks for every secret, which are fine on a developer machine only. To use
your own values, put them in a `.env` file in this folder (git-ignored), for example:

```properties
APP_SECURITY_JWT_SECRET=<head -c 32 /dev/urandom | base64>
APP_AUTH_MFA_ENCRYPTION_PASSWORD=<any long random string>
APP_AUTH_MFA_ENCRYPTION_SALT=<head -c 8 /dev/urandom | xxd -p>
```

| URL | What |
|-----|------|
| http://localhost:8080/actuator/health | Health check (the only public actuator endpoint) |
| http://localhost:8025 | Mailpit: password reset emails |
| http://localhost:16686 | Jaeger: traces of every request |

The web client runs with `ng serve` in `sale-project-web`, which forwards `/api` to this API.

### First login

The migrations create the user `admin` (`admin@sale-project.local`) without a password. Use "Forgot your
password?" in the web client, open the email in Mailpit, scan the QR code with an authenticator app (Google or
Microsoft Authenticator, Authy...) and set a password. Keep the recovery codes it shows: they appear only once.

## Tests

```bash
./gradlew test
```

The tests start PostgreSQL with Testcontainers, so Docker must be running. If Testcontainers does not find
Docker, set `DOCKER_HOST=unix:///var/run/docker.sock`.

## Build

```bash
./gradlew build -x test     # executable jar in build/libs/sale-project-api.jar
docker build -t sale-project-api .
```

The image runs with the `prod` profile, which has no fallbacks: it needs these environment variables.

| Variable | Purpose |
|----------|---------|
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | PostgreSQL connection |
| `APP_SECURITY_JWT_SECRET` | HS256 key of the access tokens |
| `APP_AUTH_MFA_ENCRYPTION_PASSWORD`, `APP_AUTH_MFA_ENCRYPTION_SALT` | Encryption of the authenticator secrets; changing them makes the stored ones unreadable |
| `APP_SECURITY_CORS_ALLOWED_ORIGINS` | Origins of the web client |
| `APP_AUTH_PASSWORD_RESET_URL` | Page of the web client that receives the reset link |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT` | SMTP server |
| `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT` | Optional: OTLP endpoint for traces |

To run the whole system (web client, API and services) with Docker, use the `sale-project-modulith` repository,
which holds this one as a submodule.
