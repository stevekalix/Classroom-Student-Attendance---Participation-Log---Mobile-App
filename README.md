# ClassTrack 2.0

An iPhone classroom attendance and participation app. SwiftUI connects to a separate Java 21 / Spring Boot 4 backend, with MySQL persistence. There are no seeded classroom records or fake runtime APIs.

## Projects

- [Frontend](ClassTrack/Frontend/README.md): iOS 17+, SwiftUI, MVVM, URLSession, Keychain, LocalAuthentication and Swift Charts. Open [ClassTrack.xcodeproj](ClassTrack/Frontend/ClassTrack.xcodeproj) on a Mac with Xcode 16 or later.
- [Backend](ClassTrack/Backend/README.md): Spring Boot 4.0.10, Spring Security, JPA/Hibernate, Flyway, BCrypt, signed JWT, Actuator and OpenAPI.
- [Architecture](ClassTrack/Documentation/Architecture.md), [database design](ClassTrack/Documentation/DatabaseDesign.md), [API reference](ClassTrack/Documentation/API-Documentation.md), [testing](ClassTrack/Documentation/Testing.md), [troubleshooting](ClassTrack/Documentation/Troubleshooting.md).
- Import [Postman collection](ClassTrack/Documentation/ClassTrack.postman_collection.json) to exercise the API.

## Start the backend

To use Aiven without installing local MySQL, follow the [Windows, macOS and AppSail cloud setup](ClassTrack/Backend/AIVEN.md). The steps below are for local MySQL with the `dev` profile.

Install Java 21 and MySQL 8.0.16+ (tested with 8.0.42). Create the local database:

```sql
CREATE DATABASE IF NOT EXISTS classtrack_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
```

The `dev` profile defaults to `localhost:3306`, database `classtrack_db`, user `root`. Override them with `DB_URL` and `DB_USERNAME`. Set `DB_PASSWORD` explicitly; no password is built into application configuration. Cloud and production profiles require all three variables.

PowerShell:

```powershell
cd ClassTrack/Backend
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
$bytes = New-Object byte[] 48
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$rng.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
$env:SPRING_PROFILES_ACTIVE = 'dev'
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'Local MySQL password' -AsSecureString)).Password
.\mvnw.cmd spring-boot:run
```

macOS/Linux:

```zsh
cd ClassTrack/Backend
export JAVA_HOME=$(/usr/libexec/java_home -v 21) # macOS
export JWT_SECRET="$(openssl rand -base64 48)"
export SPRING_PROFILES_ACTIVE=dev
read -rs 'DB_PASSWORD?Local MySQL password: '; echo
export DB_PASSWORD
chmod +x mvnw
./mvnw spring-boot:run
```

Verify `http://localhost:8080/actuator/health`. The API base is `http://127.0.0.1:8080/api/v1`. Flyway creates all tables. No teacher account exists until registration.

## Start the iPhone app

1. Open the Xcode project on a Mac and select the **ClassTrack** scheme and an iPhone simulator.
2. Set `API_BASE_URL` in [Debug.xcconfig](ClassTrack/Frontend/Config/Debug.xcconfig). The default works when the backend is on the same Mac. If the backend runs on this Windows PC, use its LAN address or local hostname, even for a simulator on a different Mac.
3. For a physical iPhone, choose your signing team, use the backend machine's LAN address, and permit local network access. See the [frontend README](ClassTrack/Frontend/README.md) for ATS details.
4. Build and run. Register, add students, mark attendance, add notes and verify the dashboard.
5. Enable biometric unlock in Settings after signing in. In Simulator, use **Features → Face ID → Enrolled** and **Matching Face**. Use the equivalent Touch ID controls where available.

## Implemented behavior

Five tabs provide Dashboard, Classrooms, Students, Attendance and More. The existing authentication, OTP recovery, Keychain and biometric flows remain in place. ClassTrack 2.0 adds classroom/subject management, historical classroom memberships, archived-student restoration, optional student contact details and photos, period-based attendance, scored participation, private attachments, feedback, leave decisions, Student 360, configurable performance scores and PDF/CSV reports.

All records remain teacher-scoped. Roll IDs stay reserved after archival. Flyway V6 extends V1–V5 without changing them; existing daily marks and unscored notes remain valid. New attendance uses student/session uniqueness. Unmarked sessions are shown separately and never automatically become absences. Default scoring is `(present + late) / marked × 100`; approved leave is excluded by default. [Calculation and API details](ClassTrack/Documentation/API-Documentation.md).

Development attachments use `ClassTrack/Backend/storage`. Production requires `STORAGE_PROVIDER=s3` with a private persistent S3-compatible bucket. See [storage and AppSail configuration](ClassTrack/Backend/README.md#classtrack-20-configuration). No deployment is performed automatically.

## Account recovery

On the sign-in screen, choose **Forgot Password?**, enter the registered email address, verify the six-digit code and choose a new password. Signing in with the new password starts a fresh session. Configure the backend SMTP account before enabling recovery for teachers. [SMTP setup and macOS / PowerShell commands](ClassTrack/Backend/README.md#password-recovery-and-smtp)

## Verification and limitations

The 2.0 backend passes Maven verification against isolated MySQL 8.0.42, including a V5-to-V6 data-preservation test. The current environment is Windows: the new Swift sources have been syntax-checked, but an iOS build, XCTest execution and physical-device checks still require Xcode on macOS. A GitHub Actions workflow provides backend and iOS verification jobs. See [current test results](ClassTrack/Documentation/Testing.md) and the [implementation inventory](ClassTrack/Documentation/Implementation-Inventory.md).

Release configuration requires your HTTPS API hostname; the example domain must be replaced. A release does not enable local-network ATS exceptions. Production deployment is not included. Use the `prod` Spring profile to require explicit database configuration and disable API documentation.
