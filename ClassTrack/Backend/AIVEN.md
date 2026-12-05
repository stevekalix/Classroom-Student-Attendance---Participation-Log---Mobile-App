# Aiven MySQL for ClassTrack

The existing Spring Boot backend supports Aiven from Windows, macOS and Zoho Catalyst AppSail. Only the backend connects to MySQL; the iOS app continues to use the backend HTTP API. A local MySQL installation is unnecessary with the `cloud` or `prod` profile.

## Connection and profiles

```text
DB_URL=jdbc:mysql://mysql-b84e500-msr962005-ac1b.i.aivencloud.com:17388/defaultdb?sslMode=REQUIRED
DB_USERNAME=avnadmin
DB_PASSWORD=<set outside the repository>
DB_SSL_MODE=REQUIRED
```

Use `jdbc:mysql://`, port `17388`, and Connector/J's `sslMode` spelling. The Aiven console's `mysql://` service URI, `ssl-mode` option and MySQL X Protocol are not JDBC configuration. Never put a password inside the JDBC URL. [.env.cloud.example](.env.cloud.example) contains configuration names and non-secret connection details; Spring does not automatically load `.env` files during direct Java/Maven execution.

| Profile | Database settings | TLS | API documentation |
|---|---|---|---|
| `dev` | Local URL/root username defaults; all `DB_*` environment overrides honored; password required | Follows local JDBC configuration | Enabled, authenticated |
| `cloud` | Explicit `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | `REQUIRED` by default | Disabled; opt in with `API_DOCS_ENABLED=true` |
| `prod` | Explicit `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | `REQUIRED` by default | Always disabled |
| No profile | Explicit database variables | Follows JDBC configuration | Disabled by default |

Select one profile. The application rejects combining `dev` with `cloud`/`prod`, missing credentials and nonstandard JDBC protocols. In cloud/prod it also checks the driver's effective TLS setting before Flyway or Hibernate connects. Hibernate validates the schema, Flyway manages migrations, and Flyway clean is disabled. SQL logging is off; production also suppresses Hibernate SQL/bind/extract logging. Existing JWT, SMTP, password recovery and upload settings remain supported.

Connector/J datasource properties take precedence over URL parameters. **Use `DB_SSL_MODE` to choose a stronger mode**, with a matching URL for clarity. Allowed cloud modes are `REQUIRED`, `VERIFY_CA`, and `VERIFY_IDENTITY`. `REQUIRED` mandates encryption but does not validate the certificate or hostname. To enable server authentication, install Aiven's CA in a JVM truststore and set `DB_SSL_MODE=VERIFY_IDENTITY`; configure the truststore securely for the runtime. [Connector/J TLS settings](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-security.html).

## Windows PowerShell

From the repository root, with Java 21 installed:

```powershell
cd ClassTrack/Backend
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
$env:SPRING_PROFILES_ACTIVE = 'cloud'
$env:DB_URL = 'jdbc:mysql://mysql-b84e500-msr962005-ac1b.i.aivencloud.com:17388/defaultdb?sslMode=REQUIRED'
$env:DB_USERNAME = 'avnadmin'
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'Aiven password' -AsSecureString)).Password
$env:DB_SSL_MODE = 'REQUIRED'
$env:JWT_SECRET = [Net.NetworkCredential]::new('', (Read-Host 'Stable JWT secret (at least 32 bytes)' -AsSecureString)).Password
& .\scripts\Check-Database.ps1
.\mvnw.cmd spring-boot:run
```

Reuse your existing JWT secret across restarts. A random new secret invalidates existing sessions. The database password prompt does not echo or save the password. These environment variables last for the current shell and its child processes.

## macOS (zsh)

```zsh
cd ClassTrack/Backend
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
export SPRING_PROFILES_ACTIVE=cloud
export DB_URL='jdbc:mysql://mysql-b84e500-msr962005-ac1b.i.aivencloud.com:17388/defaultdb?sslMode=REQUIRED'
export DB_USERNAME=avnadmin DB_SSL_MODE=REQUIRED
read -rs 'DB_PASSWORD?Aiven password: '; echo
read -rs 'JWT_SECRET?Stable JWT secret (at least 32 bytes): '; echo
export DB_PASSWORD JWT_SECRET
sh scripts/check-database.sh
sh mvnw spring-boot:run
```

Health is `http://localhost:8080/actuator/health` and the API base is `http://localhost:8080/api/v1`. The health endpoint reports overall status without database details. `/actuator/info` is exposed but retains authentication. Stopping and restarting the backend keeps the records in Aiven. Local attachment files remain on the development computer; they are separate from cloud database records.

## Zoho Catalyst AppSail

Build the existing executable jar using Java 21: `./mvnw package -DskipTests` (Windows: `.\mvnw.cmd package -DskipTests`). Upload `target/classtrack-1.0.0.jar` to a Java 21-compatible AppSail runtime and use `java -jar classtrack-1.0.0.jar` as the startup command. For CI verification, use the isolated test database described below before packaging.

Set these in AppSail's environment/secret configuration:

| Variable | Value |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `DB_URL` | The JDBC URL above |
| `DB_USERNAME` | `avnadmin`, or a suitably granted application account |
| `DB_PASSWORD` | Current Aiven password, stored as a platform secret |
| `DB_SSL_MODE` | `REQUIRED`, or `VERIFY_IDENTITY` with a configured truststore |
| `DB_POOL_MAX_SIZE` / `DB_POOL_MIN_IDLE` | `5` / `1` per running instance |
| `JWT_SECRET` | Existing stable signing secret, at least 32 bytes |
| `STORAGE_PROVIDER` | `s3` |
| `STORAGE_BUCKET`, `STORAGE_REGION`, optional `STORAGE_ENDPOINT` | Private persistent object storage |
| AWS credentials / runtime role | Existing S3 credential configuration |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM` | Existing SMTP configuration |

AppSail's `X_ZOHO_CATALYST_LISTEN_PORT` takes precedence over `PORT`; the fallback is 8080. The application binds `0.0.0.0`. Do not hardcode AppSail's assigned listen port. [AppSail configuration](https://docs.catalyst.zoho.com/en/serverless/help/appsail/appsail-configurations/).

Keep production object storage configured: the existing application intentionally rejects local attachment storage under `prod`. Database integration does not replace that requirement. Permit the deployment's outbound network access to Aiven port 17388 and configure Aiven's IP allowlist for that source as needed. Verify health and a normal authenticated request after deployment. No AppSail deployment is performed by these setup commands.

## Pool sizing and diagnostics

The read-only diagnostic opens one JDBC connection, checks TLS and service limits, then closes all statements and the connection. It never starts Spring, migrations or scheduled jobs. Run it with the same `DB_*` variables using `scripts/Check-Database.ps1` or `sh scripts/check-database.sh`.

| Variable | Default | Purpose |
|---|---|---|
| `DB_POOL_MAX_SIZE` | 5 | Maximum connections per backend instance; minimum supported value 2 |
| `DB_POOL_MIN_IDLE` | 1 | Idle connections retained per instance; can be 0 |
| `DB_CONNECTION_TIMEOUT_MS` | 30000 | Maximum time waiting to borrow a connection |
| `DB_VALIDATION_TIMEOUT_MS` | 5000 | JDBC connection validation timeout; below borrow timeout |
| `DB_IDLE_TIMEOUT_MS` | 600000 | Eviction of idle connections above minimum idle |
| `DB_MAX_LIFETIME_MS` | 1800000 | Maximum pooled connection lifetime |
| `DB_KEEPALIVE_TIME_MS` | 120000 | Idle connection keepalive; must be below max lifetime |
| `DB_CONNECT_TIMEOUT_MS` | 10000 | Connector/J network connection timeout |
| `DB_SOCKET_TIMEOUT_MS` | 60000 | Connector/J network read timeout |
| `DB_APP_INSTANCES` | 1 | Diagnostic only: total simultaneous app instances, including rollout overlap |
| `DB_CONNECTION_RESERVE` | 5 | Diagnostic only: capacity reserved for administration/other clients |

The 5 December 2026 live check reported TLS 1.3 (`TLS_AES_256_GCM_SHA384`), `max_connections=46`, no separate per-user cap, `wait_timeout=28800` seconds, `net_read_timeout=30` seconds and `net_write_timeout=60` seconds. A single instance needs at most five pooled connections; five plus the diagnostic's five-connection reserve fits the reported limit. Recheck after plan changes or scaling; this is not a promise that all remaining connections are available. [Aiven connection limits](https://aiven.io/docs/products/mysql/concepts/max-number-of-connections).

Keep the total across all instances and other applications below the smaller service/account cap. Set idle timeout and max lifetime at least one minute below MySQL's idle timeout, and below any shorter hosting/network limit. The measured server timeout accommodates the defaults; a separate AppSail/network idle limit was not available for inspection. Keepalive helps detect stale idle connections. JDBC4 validation is used without a custom test query or `autoReconnect`. [HikariCP guidance](https://github.com/brettwooldridge/HikariCP/wiki/FAQ).

The attachment journal uses a separate transaction and may borrow a second connection. A pool size of one is rejected. Under sustained concurrent uploads, monitor pool saturation and request timeouts; choose concurrency and pool sizes within the service budget. JPA transactions return their connections and open-in-view is disabled. Do not increase the pool merely to mask slow queries or leaked manual connections.

## Schema initialization and existing records

Flyway applies V1–V6 to an empty database and validates migration history on later starts. Existing migration files are unchanged. This does not copy records from local MySQL: move those only through a separately reviewed backup/import process, preserving Flyway history and foreign-key relationships. Keep database and attachment backups together.

The initial Aiven inspection found a pre-existing `students` table (`id`, `age`, `department`, `email`, `name`) without Flyway history. That layout is incompatible with ClassTrack's teacher-owned student records. The selected approach is to preserve it as `students_before_classtrack_20261205`, then initialize ClassTrack in `defaultdb`. Existing rows in that backup require a deliberate teacher/field mapping before any later import; no automatic import or deletion is configured.

For this reviewed, nonempty schema only, initialization uses a one-time Flyway baseline at version **0**, so V1 and every subsequent migration still run. Never enable `baseline-on-migrate` permanently or baseline at version 1: that could skip required tables. Ordinary application settings retain Flyway's default refusal to baseline an unrecognized nonempty schema. Do not remove Flyway history or use `ddl-auto=create`, `create-drop`, or `update` to work around a mismatch.

## Verification

`./mvnw verify` runs profile/TLS tests without any network database access and the existing integration tests against an isolated MySQL database. For integration tests, use Docker/Testcontainers or `TEST_DB_URL` pointing to a dedicated `classtrack_test_*` schema. Never set it to Aiven's `defaultdb`. See [testing instructions](../Documentation/Testing.md).

The profile tests bind Spring Boot's real Hikari datasource, exercise environment overrides, missing credentials, TLS downgrade protection, stronger TLS modes, AppSail port precedence and production logging/docs settings. They do not open connections or require live credentials.
