# Architecture

```mermaid
flowchart LR
  V[SwiftUI iPhone views] --> VM[MainActor ViewModels]
  VM --> S[Service protocols]
  S --> C[URLSession APIClient]
  C -->|JSON + Bearer JWT over HTTPS| SEC[Spring Security filters]
  SEC --> CTRL[REST controllers]
  CTRL --> SRV[Transactional services]
  SRV --> REPO[JPA repositories / specifications]
  REPO --> DB[(MySQL)]
  AUTH[AuthViewModel] --> KC[Apple Keychain]
  LA[LocalAuthentication] --> KC
  F[Flyway migrations] --> DB
```

## Separation

Frontend and Backend are independently runnable projects. Swift has no database credentials or direct database access. All persistent student/attendance/note operations pass through the backend. Java contains no biometric logic.

## MVVM

Views render published state and invoke ViewModel actions. ViewModels own asynchronous loading, validation, pagination and error/success state. Services implement protocol-based operations and encode request DTOs. APIClient builds URL requests, adds the session token, validates HTTP codes and decodes the standard envelope. Authentication and routing use EnvironmentObject; view-owned models use StateObject, injected models use ObservedObject.

The root route is login, biometric lock, or the five-tab main view. NavigationStack handles student details, attendance history and notes. Swift Charts renders server-calculated dashboard counts. Semantic system colors adapt to dark mode, with SF Symbols and text alongside attendance colors. Controls use Dynamic Type styles and accessibility labels.

## Backend boundaries

Security validates the JWT signature, issuer and expiration and loads the teacher principal. Controllers use Jakarta validation. Services resolve that principal's database identity and scope every record lookup; foreign record IDs return 404. Entity-to-DTO mappers prevent password/relationship serialization. Constructors provide dependencies. Flyway owns schema evolution; Hibernate only validates it.

Bulk attendance has one transaction. A later invalid/foreign student causes all earlier writes in that batch to roll back. Unique teacher/roll, legacy student/date, and student/session constraints protect concurrent writes. Attendance POST is an upsert, so repeated saves do not create additional days. Student DELETE archives the row and preserves children.

## Scope and operations

JWTs have no refresh or revocation table. The explicit logout API and password change increment the teacher session version and invalidate existing JWTs. Offline local logout removes Keychain state; server-side expiry still applies if the logout request could not be delivered. The IP authentication limiter is per process. Use a shared gateway limit for a multi-instance deployment. Dashboard aggregation and per-student status mapping favor clarity for a classroom-scale project; very large deployments should move count operations to aggregate queries and batch status fetches. Backend timestamps are UTC. Request dates are explicit calendar dates; omitted backend dates use UTC.


## Account recovery

The signed-out NavigationStack owns a PasswordResetViewModel. The views share it through email entry, verification and reset. Leaving a step invalidates pending UI completions. The model clears the OTP and form values on navigation and releases the reset token when the reset screen closes. AuthService uses the existing URLSession client and public recovery endpoints. Biometric unlock still calls the protected `/auth/me` endpoint.

The reset service locks a MySQL challenge row per address. Requests for unregistered addresses participate in the same expiry, attempt and send limits. An hourly cleanup removes old challenge rows. Spring Mail delivers only to the teacherâ€™s stored address after commit, outside the request thread. HMAC-SHA-256 uses a domain prefix for each digest and binds OTPs to the normalized address. Transactional verification records failed guesses even when the API rejects a code.

Reset locks the token row, verifies its expiry, changes the BCrypt hash, increments the teacherâ€™s session version and consumes the token in one transaction. Each protected request checks the signed JWT version against the teacher row already loaded to authenticate the principal. Existing JWTs without the version claim are treated as version zero. The IP limiter uses separate process-local buckets for recovery and sign-in/registration. The database enforces the per-address limits across instances.


## ClassTrack 2.0 modules

```mermaid
flowchart LR
  UI[Five SwiftUI tabs / Student 360] --> VM[Academic and session ViewModels]
  VM --> API[AcademicService / APIClient]
  API --> CTRL[Academic / Participation / Care / Analytics / Report controllers]
  CTRL --> ACCESS[AcademicAccess ownership checks]
  CTRL --> SERVICES[Transactional domain services]
  SERVICES --> JPA[JPA entities / repositories / explicit mappers]
  SERVICES --> AGG[Named-parameter SQL aggregates]
  JPA --> DB[(MySQL / Flyway V6)]
  AGG --> DB
  SERVICES --> STORAGE[FileStorageService]
  STORAGE --> LOCAL[Development filesystem]
  STORAGE --> S3[Private persistent S3-compatible bucket]
  JOURNAL[Storage journal / scheduled cleanup] --> DB
  JOURNAL --> STORAGE
```

`AcademicRequests` contains validated write DTOs; `AcademicMapper` exposes explicit response maps and never serializes JPA graphs, password hashes or storage keys. Existing controllers and DTOs stay available for daily attendance and progress notes. New writes use the same teacher identity loaded by JWT authentication.

Membership intervals are inclusive at `start_date`, exclusive at `end_date`. Transfers and archive/restore operations retain intervals. Session eligibility derives from membership at the session date; already-recorded session marks remain eligible even if a later backdated transfer changes membership. Legacy daily marks are a separate recorded session and are never assigned an invented subject. Legacy classroom assignments are derived from existing classroom strings during migration.

Analytics uses database aggregation, shared inclusive date ranges and a UTC today cutoff. Raw counts retain original statuses; approved leave changes the calculation numerator/denominator only. Attendance and participation must both have data before a combined score is returned. Ranking aggregates are batched by student instead of invoking one summary API per student.

Uploads validate every file before writing. Random object keys and a separately committed storage journal handle failed transactions and process crashes. Metadata and journal activation commit together. A cleanup worker checks references before deleting an old incomplete object; failed deletes remain queued for retry. Deletion does not rely on AppSail's container lifecycle. Downloads require the owning teacher's JWT and use `no-store` responses.

Reports use PDFBox with repeated table headings, wrapping, page numbers, and multi-page output. CSV emits a UTF-8 BOM, quotes every cell and neutralizes formula prefixes. SwiftUI downloads reports privately and opens them with Quick Look / ShareLink. `REPORT_FONT_PATH` enables a Unicode font; the built-in PDF font substitutes unsupported glyphs with `?`.

The UI shares date ranges between Student 360 summaries and histories. Changes notify existing screens through `recordsChanged`. File transfer progress uses URLSession delegate callbacks. Camera access is declared in both Info.plists; PhotosPicker and fileImporter use system pickers. Production API URLs retain the existing HTTPS checks.
