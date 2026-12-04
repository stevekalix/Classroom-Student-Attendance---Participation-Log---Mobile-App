# ClassTrack backend

## Docker quick start (Windows)

Start Docker Desktop with Linux containers, then run from this folder:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\Start-Docker.ps1
```

This creates local secrets if absent and starts the Java 21 backend plus a separate persistent MySQL database. See [Docker setup and troubleshooting](DOCKER.md). The host MySQL database is not migrated or modified.


## Requirements and configuration

Java 21, MySQL 8.0.16+ and internet access for initial Maven resolution. The official Maven Wrapper pins Maven 3.9.11; a system Maven installation is optional. Spring Boot 4.0.10 manages Spring Framework/Security/Data, Hibernate, Jackson, Flyway, Connector/J, JUnit and Mockito. Springdoc 3.0.0 is compatible with Spring Boot 4; JJWT 0.12.6 provides JWT signing and validation.

| Variable | Default / requirement |
|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/classtrack_db?connectionTimeZone=UTC` locally |
| `DB_USERNAME` | `root` locally |
| `DB_PASSWORD` | `root123` locally |
| `JWT_SECRET` | Required, at least 32 UTF-8 bytes; generate a random value |
| `JWT_EXPIRATION_SECONDS` | `3600` |
| `PORT` | `8080` |
| `SPRING_PROFILES_ACTIVE` | Set `dev` for local API docs, `prod` for deployment |
| `API_DOCS_ENABLED` | `false` unless dev profile enables it |

The production profile requires all database variables explicitly and disables docs. Use a dedicated least-privilege database account and HTTPS ingress in production. Do not commit secrets. The application never sends database credentials to the iPhone.

## Run

Create `classtrack_db` in MySQL (see [root instructions](../../README.md)), set `JWT_SECRET`, and run:

```powershell
.\mvnw.cmd spring-boot:run
```

```sh
./mvnw spring-boot:run
```

Health: `http://localhost:8080/actuator/health`.

Build executable jar: `./mvnw package -DskipTests`. Run: `java -jar target/classtrack-1.0.0.jar`. The same environment variables apply.

## API documentation

With the dev profile, Swagger UI is at `http://localhost:8080/swagger-ui/index.html` and OpenAPI JSON at `/v3/api-docs`. Both **require a Bearer token**, including the UI's asset and specification requests. Register/login using Postman, then use an HTTP-header browser extension scoped to this local origin to attach `Authorization: Bearer <token>` to all requests. Do not enable that rule for other sites. Alternatively fetch `/v3/api-docs` with the bearer header and import it into Postman. The supplied Postman collection works without Swagger.

Authentication is required everywhere except the six public authentication POST routes and `/actuator/health`. API docs are deliberately not publicly whitelisted.

## Tests

```sh
./mvnw test
```

With no `TEST_DB_URL`, integration tests start a disposable MySQL 8.0.42 container (Docker must be running). To use local MySQL instead, create a **new** `classtrack_test_<unique_suffix>` schema and set `TEST_DB_URL`, optionally `TEST_DB_USERNAME` and `TEST_DB_PASSWORD`. Tests reject URLs that do not use the dedicated test prefix. They do not drop or clear development data. Test accounts use random emails; repeated runs can share a test schema without collisions.

See [Testing](../Documentation/Testing.md) for PowerShell commands, memory limits and test coverage.

## Design notes

Controllers validate DTOs and delegate to transactional service interfaces/implementations. Services derive the teacher from Spring Security, never from request-body ownership fields. JPA repositories and specifications scope every operation to that teacher. DTOs avoid serializing password hashes and lazy entity relationships. MySQL uniqueness constraints provide a race-safe last line of defense; simultaneous conflicting writes return 409 and can be retried.

Login and registration are limited to 20 requests per source IP per minute. This limiter is bounded and process-local; use a shared gateway limit if deploying multiple instances. Forwarded headers are not trusted for rate-limit identity. Tokens are valid for one hour by default. Logout removes the local token; there is no server revocation list or refresh-token endpoint. Rotating `JWT_SECRET` invalidates all outstanding tokens.

## Password recovery and SMTP

Flyway applies V5 at startup. The authentication API accepts a registered email, verifies the emailed code, and exchanges it for a single-use reset token. Completing a reset revokes every JWT issued under the previous password, including sessions stored in the iPhone Keychain.

| Environment variable | Value |
|---|---|
| `MAIL_HOST`, `MAIL_PORT` | Authenticated SMTP endpoint with STARTTLS, default `smtp.gmail.com:587` |
| `MAIL_USERNAME` | SMTP account name, normally the full sender email |
| `MAIL_PASSWORD` | SMTP credential issued by the provider |
| `MAIL_FROM` | Provider-authorized sender, defaults to `MAIL_USERNAME` |

For an eligible Gmail account, enable 2-Step Verification, generate an app password for ClassTrack, and use it as `MAIL_PASSWORD`. Organization policies, Advanced Protection and security-key-only setups can restrict availability. [Google Account Help](https://support.google.com/accounts/answer/185833?hl=en)

Use a stable `JWT_SECRET` from your secret store across restarts and replicas. It also keys the recovery digests. The following commands prompt for database, JWT and SMTP secrets. Use a random JWT key of at least 32 bytes. Create `classtrack_db` and grant the database account permission to apply Flyway migrations first.

**macOS (zsh)**, from the repository root

```zsh
cd ClassTrack/Backend
export DB_URL='jdbc:mysql://127.0.0.1:3306/classtrack_db?connectionTimeZone=UTC'
read 'DB_USERNAME?Database user: '
read -rs 'DB_PASSWORD?Database password: '; echo
read -rs 'JWT_SECRET?JWT signing secret: '; echo
export DB_USERNAME DB_PASSWORD JWT_SECRET
export MAIL_HOST=smtp.gmail.com MAIL_PORT=587
read 'MAIL_USERNAME?SMTP user: '
read -rs 'MAIL_PASSWORD?SMTP credential: '; echo
export MAIL_USERNAME MAIL_PASSWORD MAIL_FROM="$MAIL_USERNAME"
chmod +x mvnw
./mvnw spring-boot:run
```

**Windows PowerShell**, from the repository root

```powershell
cd ClassTrack/Backend
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/classtrack_db?connectionTimeZone=UTC'
$env:DB_USERNAME = Read-Host 'Database user'
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'Database password' -AsSecureString)).Password
$env:JWT_SECRET = [Net.NetworkCredential]::new('', (Read-Host 'JWT signing secret' -AsSecureString)).Password
$env:MAIL_HOST = 'smtp.gmail.com'
$env:MAIL_PORT = '587'
$env:MAIL_USERNAME = Read-Host 'SMTP user'
$env:MAIL_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'SMTP credential' -AsSecureString)).Password
$env:MAIL_FROM = $env:MAIL_USERNAME
.\mvnw.cmd spring-boot:run
```

For Docker Compose, set the same mail variables in the backend's ignored `.env` file. SMTP has a five-second connection, read and write timeout. An unconfigured sender produces a generic 503 on code requests. Login, registration and health remain available. After commit, a bounded in-memory worker delivers the message. A server restart, full delivery queue or provider failure can require a resend after the cooldown. Operators receive a sanitized warning on delivery failures.

Recovery settings in `application.properties` use the prefix `app.password-reset.` and can be overridden with Spring Boot configuration.

| Setting | Default |
|---|---|
| `otp-expiration-minutes` | 5 |
| `resend-cooldown-seconds` | 60 |
| `max-attempts` | 5 per code |
| `token-expiration-minutes` | 10 |
| `max-sends-per-hour` | 5 per normalized address |

The mobile countdown and expiry copy use the shipped 60-second and five-minute defaults. Keep them aligned if changing these settings.
