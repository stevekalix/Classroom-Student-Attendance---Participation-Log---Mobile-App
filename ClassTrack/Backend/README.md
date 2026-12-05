# ClassTrack backend

## Aiven cloud database

Use the existing backend with Aiven on Windows, macOS or AppSail, without installing local MySQL. See [Aiven setup, connection checks and pool sizing](AIVEN.md) and [.env.cloud.example](.env.cloud.example). Use `cloud` for development against Aiven or `prod` on AppSail. Database passwords come only from `DB_PASSWORD`.

## Docker quick start (Windows)

Start Docker Desktop with Linux containers, then run from this folder:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\Start-Docker.ps1
```

This creates local secrets if absent and starts the Java 21 backend plus a separate persistent MySQL database. See [Docker setup and troubleshooting](DOCKER.md). The host MySQL database is not migrated or modified.


## Requirements and configuration

Java 21, access to MySQL 8.0.16+ (local or cloud), and internet access for initial Maven resolution. The official Maven Wrapper pins Maven 3.9.11; a system Maven installation is optional. Spring Boot 4.0.10 manages Spring Framework/Security/Data, Hibernate, Jackson, Flyway, Connector/J, JUnit and Mockito. Springdoc 3.0.0 is compatible with Spring Boot 4; JJWT 0.12.6 provides JWT signing and validation.

| Variable | Default / requirement |
|---|---|
| `DB_URL` | Required except for the local default in `dev`: `jdbc:mysql://localhost:3306/classtrack_db?connectionTimeZone=UTC` |
| `DB_USERNAME` | Required except for the `dev` default `root` |
| `DB_PASSWORD` | Required in every profile; no built-in password |
| `JWT_SECRET` | Required, at least 32 UTF-8 bytes; generate a random value |
| `JWT_EXPIRATION_SECONDS` | `3600` |
| `PORT` | Fallback when AppSail's `X_ZOHO_CATALYST_LISTEN_PORT` is absent; otherwise 8080 |
| `SPRING_PROFILES_ACTIVE` | `dev` for local MySQL, `cloud` for Aiven development, `prod` for deployment |
| `API_DOCS_ENABLED` | `false` unless dev profile enables it |

The production profile requires all database variables explicitly and disables docs. Use a dedicated least-privilege database account and HTTPS ingress in production. Do not commit secrets. The application never sends database credentials to the iPhone.

## Run

For local MySQL, create `classtrack_db` (see [root instructions](../../README.md)), set `SPRING_PROFILES_ACTIVE=dev`, `DB_PASSWORD` and `JWT_SECRET`, and run. For Aiven, follow [the cloud instructions](AIVEN.md) instead.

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


## ClassTrack 2.0 configuration

Java 21 and MySQL 8.0.16+ remain required. V6 is applied automatically by Flyway; V1–V5 are unchanged. Back up the database before upgrading a production installation. Hibernate stays in `validate` mode; deployments do not recreate data. Existing daily endpoints remain available. See the [updated API reference](../Documentation/API-Documentation.md).

Copy values from [.env.example](.env.example) into your shell or platform configuration. Spring does not automatically read `.env` when launched directly; Docker Compose does. No credentials are included in the example.

| Variable | Purpose / default |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | MySQL connection; all required in `cloud`/`prod`, password always required |
| `JWT_SECRET` | Required signing secret, at least 32 bytes; generate a random value |
| `PORT` | Fallback after `X_ZOHO_CATALYST_LISTEN_PORT`, otherwise 8080 |
| `SPRING_PROFILES_ACTIVE` | `dev` for local MySQL; `cloud` for Aiven development; `prod` on AppSail |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD` | SMTP; existing `MAIL_*` aliases remain supported |
| `MAIL_FROM` | Verified sender address |
| `STORAGE_PROVIDER` | `local` for development; `s3` for production |
| `STORAGE_LOCAL_ROOT` | Local private directory, default `./storage` |
| `STORAGE_BUCKET` | Private object-storage bucket for `s3` |
| `STORAGE_ENDPOINT` | Optional HTTPS S3-compatible endpoint; empty uses AWS |
| `STORAGE_REGION` | Signing region, default `us-east-1` |
| `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_SESSION_TOKEN` | Standard AWS SDK credential chain; instance roles also work |
| `MAX_UPLOAD_SIZE` | Spring DataSize syntax, default `20MB` per file |
| `MAX_ATTACHMENT_COUNT` | Default 10 per participation or leave |
| `MAX_UPLOAD_REQUEST_SIZE` | Default `210MB` |
| `UPLOAD_ALLOWLIST` | Comma-separated subset of the documented safe supported extensions |
| `REPORT_FONT_PATH` | Optional readable TrueType font with required language coverage |

Local storage is rejected under `prod` to prevent permanent documents being written to temporary containers. The cloud implementation uses the AWS S3 API; it supports AWS S3 or a service with compatible signing and API behavior. A native Stratus OAuth adapter is not included. Do not assume Stratus is interchangeable with S3 without provider verification. The object bucket must remain private and survive redeployment. Grant only the bucket's get/put/delete permissions. AWS SDK credential setup is described in its [official guide](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/credentials.html).

Multipart files use extension, claimed MIME, and signature checks. ZIP/OOXML uploads have entry count and expanded-size limits, reject traversal names, macro payloads and common executable extensions. Binary data is not written to MySQL. A durable journal retries orphan cleanup after one hour. Back up both MySQL and the object bucket. Archived records retain their data.

### Build and run

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
$env:SPRING_PROFILES_ACTIVE = 'dev'
# Set JWT_SECRET and your database credentials in this shell.
.\mvnw.cmd verify
.\mvnw.cmd spring-boot:run
```

`verify` runs integration tests in an isolated Testcontainers MySQL instance when Docker is available. To use local MySQL, create a dedicated `classtrack_test_*` schema and set `TEST_DB_URL`, `TEST_DB_USERNAME`, `TEST_DB_PASSWORD`; never point tests at the application database. The migration test creates and drops its own temporary `classtrack_test_migration_*` schema, so the test user needs those privileges.

The executable artifact remains `target/classtrack-1.0.0.jar` for compatibility with the existing Docker packaging. The product interface is version 2.0. The local Compose setup uses the dev profile and persistent `mysql-data` / `attachment-data` volumes. Removing either volume destroys that volume's stored data.

### AppSail and CI

Build the JAR, select a Java 21-compatible runtime, and use `java -jar classtrack-1.0.0.jar` as the startup command. AppSail supplies `X_ZOHO_CATALYST_LISTEN_PORT`; configuration consumes it directly. See [AppSail configuration](https://docs.catalyst.zoho.com/en/serverless/help/appsail/appsail-configurations/).

Use `prod`, external MySQL, a private persistent bucket, SMTP credentials and an HTTPS API hostname. Aiven uses mandatory TLS (`DB_SSL_MODE=REQUIRED`); stronger certificate/hostname verification requires `DB_SSL_MODE=VERIFY_IDENTITY` and a trusted CA. See [Aiven environment variables and TLS configuration](AIVEN.md). Verify `/actuator/health`, a teacher login and a private attachment round trip after deployment. Run a redeployment check to confirm previously uploaded files remain accessible.

[GitHub Actions](../../.github/workflows/verify.yml) builds/tests Java and iOS and uploads artifacts. It contains no deployment job. Publishing to AppSail requires explicit approval and account-specific configuration; no deployment or remote push was performed during this implementation.
