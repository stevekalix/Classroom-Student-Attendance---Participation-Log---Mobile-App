# MySQL schema

Database: `classtrack_db`. Migrations are in [db/migration](../Backend/src/main/resources/db/migration). Tables use InnoDB with UTF-8 database collation. Identifiers are BIGINT/Java Long/Swift Int64. Timestamps use UTC DATETIME(6); enrollment and attendance use DATE.

```mermaid
erDiagram
 TEACHERS ||--o{ STUDENTS : owns
 TEACHERS ||--o{ PROGRESS_NOTES : writes
 STUDENTS ||--o{ ATTENDANCE : has
 STUDENTS ||--o{ PROGRESS_NOTES : has
 TEACHERS {
  bigint id PK
  varchar full_name
  varchar email UK
  varchar password_hash
  varchar role
  datetime created_at
  datetime updated_at
 }
 STUDENTS {
  bigint id PK
  bigint teacher_id FK
  varchar full_name
  varchar roll_id
  varchar class_name
  varchar subject_group
  date enrollment_date
  text academic_notes
  bit is_active
  datetime created_at
  datetime updated_at
 }
 ATTENDANCE {
  bigint id PK
  bigint student_id FK
  date attendance_date
  varchar status
  datetime created_at
  datetime updated_at
 }
 PROGRESS_NOTES {
  bigint id PK
  bigint student_id FK
  bigint teacher_id FK
  varchar category
  text content
  datetime created_at
  datetime updated_at
 }
```

- Unique `teachers.email`; emails are stripped and normalized to lowercase before storage.
- Unique `(students.teacher_id, students.roll_id)`, including archived students. Different teachers can reuse the same roll ID.
- Unique `(attendance.student_id, attendance.attendance_date)`. Status CHECK permits PRESENT, ABSENT, LATE. Unmarked means no row exists.
- Foreign keys preserve referential integrity. No cascading physical student delete is exposed.
- Indexes support active rosters, attendance dates and recent notes.
- Attendance and notes remain readable by their owner after a student is archived. Inactive students are excluded from dashboard totals and recent lists.
- Attendance before enrollment is rejected with 422. Repeated attendance POST updates the existing record. Bulk inputs with repeated student/date keys are rejected before writes.

Setup:

```sql
CREATE DATABASE IF NOT EXISTS classtrack_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
```

Flyway runs V1–V5 at startup. Do not edit applied migrations; add a new version for later schema changes. `ddl-auto=validate` prevents Hibernate from silently changing the schema.


## V5 password recovery

The migration adds `teachers.session_version BIGINT NOT NULL DEFAULT 0` and creates `password_reset_tokens`. Its primary key is `id`. Unique indexed `email_key` identifies a normalized email by keyed digest. Nullable `user_id` references `teachers.id`; an unknown address keeps only a keyed identifier. `reset_token_hash` has a unique index for single-use lookup. `last_sent_at` is indexed for cleanup.

Each challenge stores `otp_hash`, `otp_expires_at`, `reset_token_hash`, `reset_token_expires_at`, `verified_at`, `consumed_at`, `failed_attempts`, `last_sent_at` and `created_at`. The hourly send limit uses `send_window_start` and `send_count`. Reissuing a code replaces the challenge under a row lock. Successful reset clears the token digest and increments the teacher’s session version. Under default settings hourly cleanup removes challenges last sent over 24 hours ago. [V5 migration](../Backend/src/main/resources/db/migration/V5__password_recovery.sql)
