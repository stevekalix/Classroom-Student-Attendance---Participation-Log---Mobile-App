# ClassTrack 2.0 verification â€” 5 December 2026

## Executed in this workspace

Environment: Windows PowerShell, Java 21, MySQL 8.0.42. Tests used a dedicated `classtrack_test_v2_20261205` schema, never the application database. `mvnw.cmd verify` produced the executable `Backend/target/classtrack-1.0.0.jar`.

| Suite | Tests | Result |
|---|---:|---|
| AcademicIntegrationTest | 12 | Passed |
| AcademicUnitTest | 3 | Passed |
| MigrationUpgradeTest | 1 | Passed |
| ApiIntegrationTest | 3 | Passed |
| RecoveryIntegrationTest | 6 | Passed |
| RecoveryUnitTest | 2 | Passed |
| ServiceUnitTest | 4 | Passed |
| **Total** | **31** | **0 failures, 0 errors, 0 skipped** |

Coverage includes existing registration/login/recovery, JWT/session isolation, student CRUD and archive/restore, classroom/subject APIs, inclusive date boundaries, future-session exclusion, no-data/unmarked handling, late credit, session upserts, bulk rollback, all approved-leave policies, overlapping and concurrent leave approvals, participation scoring/validation, private upload/download/deletion, signature/extension/path/size rejection, attachment count limits, leave attachments, preferences validation, roster filters, reports and logout revocation.

The migration test builds V5 in its own temporary schema, inserts legacy student/attendance/note fixtures, migrates to V6, checks retained values and unscored notes, validates Flyway, then drops only that test-created schema. Test fixtures are confined to test code and isolated test databases; the runtime has no seeded students or mock endpoints.

Changed Swift files passed a tree-sitter syntax parse, all new Swift sources have Xcode file/build references, both Info.plists parse and declare camera usage, and the Postman collection parses as JSON. These checks do **not** substitute for Swift type checking or XCTest.

## Not executed for this revision

- Xcode build, iOS XCTest/UI tests and simulator/device acceptance: macOS/Xcode is unavailable in this Windows workspace.
- Physical Face ID/Touch ID, camera, Files/Photos system pickers, Quick Look rendering, share-sheet behavior and accessibility device checks.
- A live S3-compatible service round trip, AppSail deployment or redeployment persistence check; no cloud credentials/deployment authorization were supplied.
- GitHub-hosted workflow execution. The workflow is prepared locally and has not been pushed or run remotely.

## Reproduce backend verification

Create a dedicated `classtrack_test_*` schema. The test account needs permission to create/drop the separate `classtrack_test_migration_*` schema used by the migration test.

```powershell
cd ClassTrack/Backend
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
$env:TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3306/classtrack_test_local?connectionTimeZone=UTC'
$env:TEST_DB_USERNAME = 'YOUR_TEST_USER'
$env:TEST_DB_PASSWORD = 'YOUR_TEST_PASSWORD'
.\mvnw.cmd verify
```

With Docker available, omit TEST_DB_* and Testcontainers starts isolated MySQL 8.0.42. Never configure tests against the application's schema. Surefire XML/text reports are under `Backend/target/surefire-reports`. The local test schema is retained for inspection; no application database was modified.

## iOS verification

On a Mac:

```sh
xcrun simctl list devices available
xcodebuild -project ClassTrack/Frontend/ClassTrack.xcodeproj -scheme ClassTrack \
  -destination 'platform=iOS Simulator,name=YOUR_INSTALLED_IPHONE' test
```

New XCTest cases check date/scope serialization, participation and attachment Codable contracts, numeric chart group keys, pagination/error recovery, explicit session-mark state, authenticated file expiry, leave-decision requests and report query propagation. Existing authentication/recovery/UI tests remain. Two additional live-backend UI tests cover five-tab navigation, student search/Student 360/date controls, participation form validation, document picker/preview, leave approval and report generation. They skip unless explicitly configured with `CLASSTRACK_UI_EMAIL`, `CLASSTRACK_UI_PASSWORD`, `CLASSTRACK_UI_STUDENT_NAME`, `CLASSTRACK_UI_STUDENT_ROLL`, `CLASSTRACK_UI_PARTICIPATION_TITLE`, `CLASSTRACK_UI_ATTACHMENT_NAME`, and `CLASSTRACK_UI_LEAVE_REASON`. Use disposable records in the current month; the leave test approves its supplied request. Build API_BASE_URL for that same isolated backend. No test authentication bypass or fake data source is compiled into the runtime.

Acceptance sequence:

1. Register and sign in; verify incorrect credentials, expiry, OTP recovery, profile-name update, password change and session revocation. Recheck biometric cancellation, background lock and changed enrollment.
2. Create classrooms and subjects. Add, search, edit, filter, archive and restore a student. Transfer/remove membership and confirm historical records remain in their original classroom.
3. Load a period, leave one student unmarked, save present/absent/late, correct history and retry an interrupted save. Confirm old daily records remain accessible. Validate the 88% example and date boundaries.
4. Add scored and unscored activities. Filter/search/edit/archive them. Choose photos and documents, capture a photo, inspect progress, retry a failed upload, preview PDF/image/Office files, share originals and remove an attachment. Check unsupported/oversized uploads.
5. Record feedback and medical leave; add documents, approve/reject and check overlap errors. Change leave policy and confirm original attendance marks are untouched.
6. Open Student 360, change its shared date range, inspect breakdowns/trends, low-attendance warnings and incomplete scores. Confirm no stale results after failed loading.
7. Generate every PDF/CSV type, including a multi-page export, multilingual names using a configured font, quotes/newlines and formula-like CSV values. Preview, save and share.
8. Check dark/light modes, large text, VoiceOver labels, empty classroom, offline retry and an account with no records. Verify the five main tabs and More navigation.
9. With approved cloud configuration, upload a private file, restart/redeploy and download it again; verify another teacher receives404.

## Earlier revision history

The following record describes the pre-2.0 revision. Its previous simulator results do not validate the current changes.

# Testing and verification

## Password recovery verification on 2026-12-04

Java 21, Spring Boot 4.0.10, Flyway and Hibernate ran against a fresh MySQL 8.4.11 instance on loopback. The Maven Wrapper completed `clean verify` and produced the executable jar. All 15 JUnit tests passed. Migrations V1Ã¢â‚¬â€œV5 and Hibernate schema validation ran during application startup. Automated integration tests intercepted Spring Mail messages, checked the recipient and extracted the randomly generated OTP.

Coverage includes unknown-address response parity, configured and missing SMTP credentials, valid/invalid/expired codes, persisted attempt limits, email and IP limits, resend and replay, invalid/expired tokens, concurrent consumption, weak/unchanged/mismatched passwords, successful login after reset, old-password rejection and rejection of previously issued JWTs. A signed JWT issued before the version claim was introduced is accepted before reset and rejected afterward. The pre-existing classroom workflow also passed.

Run `chmod +x mvnw && ./mvnw clean verify` from Backend with Docker available, or set the isolated MySQL test variables described below. On Windows use `.\mvnw.cmd clean verify`.

On Xcode 27.2 with an iPhone 18 Pro simulator running iOS 27.2, the shared ClassTrack scheme built the app and both test targets. All 11 unit tests and four UI tests passed. The full-flow UI test used the packaged backend, a separate fresh MySQL schema and a local SMTP receiver with authentication and verified STARTTLS. It read the actual generated email, entered its code on the simulator, submitted the new password and saw the success alert back at sign-in. Delivery to an external provider and biometric hardware were outside this run.

The simulator suite includes service/validation tests, loading and error recovery, abandoned navigation, leading-zero OTP paste, form cleanup, password toggles, and back navigation. The optional `testRecoveryThroughLocalMailbox` runs against a real backend with a disposable teacher and a test SMTP mailbox. Supply an address that exists only in the test schema and configure the test SMTP receiver to write its latest raw message to a private local file accessible to the simulator. The test changes that teacher's password.

```zsh
cd ClassTrack/Frontend
export TEST_RUNNER_CLASSTRACK_UI_RECOVERY_EMAIL='disposable-teacher@example.test'
export TEST_RUNNER_CLASSTRACK_UI_MAIL_FILE='/private/tmp/your-test-mailbox/latest.eml'
xcodebuild -project ClassTrack.xcodeproj -scheme ClassTrack \
  -destination 'platform=iOS Simulator,name=iPhone 18 Pro' \
  -parallel-testing-enabled NO API_BASE_URL='http://127.0.0.1:8080/api/v1' test
```

Without the two mailbox variables, XCTest skips only the live-mail workflow. The other simulator tests can run with the backend stopped.

## Historical verification on 2026-11-25

Environment: Windows 11, Oracle JDK 21.0.5, Maven 3.9.11, MySQL 8.0.42, Spring Boot 4.0.10.

| Check | Result |
|---|---|
| Java production compilation (58 source files) | Passed |
| `mvn verify` and executable Spring Boot jar packaging | Passed |
| JUnit/Mockito/MockMvc tests | 6 passed, 0 failures, 0 errors, 0 skipped |
| Flyway migrations V1Ã¢â‚¬â€œV4 against a new isolated MySQL schema | Passed |
| Hibernate schema validation against MySQL | Passed |
| Authenticated `/v3/api-docs` runtime generation | Passed with Springdoc 3.0.0 |
| Official Maven Wrapper `mvnw.cmd -version` | Maven 3.9.11 / Java 21 verified |
| Packaged jar on local port 18080 | Started successfully |
| Actual HTTP health, registration, student creation, attendance save, dashboard calculation | Passed; health UP and expected 100% attendance |
| Editor diagnostics | No errors reported after cleanup |
| Swift source memberships in Xcode project | All source files referenced |
| Info.plist, shared scheme XML, asset catalog JSON syntax | Passed |
| Xcode compile / XCTest / iPhone simulator / device biometrics | Not run: macOS and Apple SDKs unavailable |
| Docker/Testcontainers execution path | Supplied, not executed; local isolated MySQL path was used |

The temporary HTTP verification server was stopped after testing. The development database was not used for tests. Test data remains in the isolated `classtrack_test_*` schema; its generated name is recorded locally in Backend/target/test-schema.txt. The test suite contains no database drops. Remove that schema manually when no longer needed.

The initial test attempt hit the machine's native-memory limit. Limiting the Maven and test JVM heap to 256 MB and processor count to two resolved it. The final Java compiler reported no warnings. Mockito/Spring's testing infrastructure emitted a JDK dynamic-agent warning during test startup; this did not affect test results.

## Backend coverage

[ApiIntegrationTest](../Backend/src/test/java/com/classtrack/ApiIntegrationTest.java) has two broad integration scenarios with individual assertions for:

- Registration, login, wrong credentials, account lookup, input validation.
- Protected routes, missing/expired JWT, authenticated OpenAPI and public health.
- Student create/get/update/archive, duplicate roll ID, combined search/filter, pagination constraints.
- Cross-teacher get/edit/delete of students and notes, and attendance mutation denial.
- Attendance upsert retaining one record ID, status editing, batch updates and atomic rollback after a later invalid row.
- Before-enrollment rejection, history/summary and rounded percentage.
- Unmarked exclusion from the attendance denominator and dashboard totals.
- Note create/list/update/delete, and history/notes preserved after student archive.

[ServiceUnitTest](../Backend/src/test/java/com/classtrack/ServiceUnitTest.java) has four focused tests for attendance math, JWT signature/secret handling, duplicate batch rejection before writes, and ownership lookup isolation.

## Run against Docker

Start Docker and run `./mvnw test` (Windows: `.\mvnw.cmd test`). With no TEST_DB_URL, Testcontainers starts MySQL 8.0.42 on an isolated random host port.

## Run against local MySQL

Create a fresh test schema first, for example:

```sql
CREATE DATABASE classtrack_test_manual CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
```

PowerShell from Backend:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
$env:TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3306/classtrack_test_manual'
$env:TEST_DB_USERNAME = 'root'
$env:TEST_DB_PASSWORD = 'root123'
$env:MAVEN_OPTS = '-Xmx256m -XX:ActiveProcessorCount=2'
.\mvnw.cmd verify '-DargLine=-Xmx256m -XX:ActiveProcessorCount=2'
```

Tests only accept local-override URLs whose database name begins `classtrack_test_`. They set a dedicated test JWT secret and never require your application secret. Reports are under Backend/target/surefire-reports.

## iOS tests and acceptance

The unit and UI test targets are included in the shared scheme. Run Product Ã¢â€ â€™ Test on a Mac, or use the command in [Frontend README](../Frontend/README.md). Source tests cover validation, matching JSON fields/enums, 64-bit identifiers, calculation rules, combined search/filter query construction, ViewModel error recovery, network error handling, empty deletes, and authentication navigation.

Physical-device acceptance covers Face ID/Touch ID success, cancellation, changed enrollment, LAN/ATS configuration, dark mode and large Dynamic Type.