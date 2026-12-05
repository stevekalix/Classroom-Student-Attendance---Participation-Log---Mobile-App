# Database design — ClassTrack 2.0

MySQL 8.0.16+ / InnoDB, UTF-8, UTC timestamps. Flyway owns DDL; Hibernate validates. Existing migrations V1–V5 are unchanged. V6 extends the existing schema without dropping records.

```mermaid
erDiagram
  teachers ||--o{ students : owns
  teachers ||--o{ classrooms : owns
  teachers ||--o{ subjects : owns
  teachers ||--o| teacher_preferences : configures
  teachers ||--o{ password_reset_tokens : recovers
  classrooms ||--o{ subjects : contains
  classrooms ||--o{ classroom_memberships : records
  students ||--o{ classroom_memberships : joins
  classrooms ||--o{ attendance_sessions : schedules
  subjects ||--o{ attendance_sessions : teaches
  students ||--o{ attendance : receives
  attendance_sessions |o--o{ attendance : marks
  students ||--o{ progress_notes : participates
  subjects |o--o{ progress_notes : categorizes
  classrooms |o--o{ progress_notes : snapshots
  progress_notes ||--o{ participation_attachments : supports
  students ||--o{ teacher_feedback : receives
  subjects |o--o{ teacher_feedback : relates
  students ||--o{ leave_requests : requests
  leave_requests ||--o{ leave_attachments : supports
```

| Table | Key additions / guarantees |
|---|---|
| `teachers` | Existing BCrypt password, unique email, session version, timestamps |
| `students` | Existing teacher/roll uniqueness retained, classroom reference, optional email/phone/department/section/year/photo key, soft archive |
| `classrooms` | Owner, name, department, section, academic year, semester, description, active flag |
| `subjects` | Owner and classroom FKs; unique `(classroom_id, code)`; archive flag |
| `classroom_memberships` | Student/classroom/teacher FKs; inclusive start and exclusive end; historical intervals retained |
| `attendance_sessions` | Owner, classroom, subject, date, period; unique `(classroom_id, session_date, period)` |
| `attendance` | Existing rows retained; optional session and classroom references; unique student/session and legacy student/date constraints |
| `progress_notes` | Reused for participation: optional subject/classroom, title/date, nullable marks, feedback, archive flag; paired-mark check constraint |
| `participation_attachments` | Parent, uploader, original name, opaque storage key, MIME, bytes, timestamps |
| `teacher_feedback` | Student/teacher/optional subject, category/title/description, optional 1–5 rating, date |
| `leave_requests` | Student/teacher, inclusive dates, type/reason, pending/approved/rejected, remarks and decision timestamp |
| `leave_attachments` | Private file metadata, same storage contract as participation files |
| `teacher_preferences` | One per teacher; defaults 75% minimum, 10 marks, 60/40 weights, excluded leave; optional semester dates |
| `storage_objects` | Durable journal: WRITING, LIVE, DELETE. Referenced object checks prevent accidental cleanup |
| `password_reset_tokens` | Existing OTP/reset HMAC, expiration, consumption and rate-limit state retained |

## Migration rules

V6 derives classrooms from distinct existing `(teacher_id, class_name)` values. This copies actual user data; it does not seed sample classrooms or students. Current student classroom references and initial membership intervals are populated from those records. Archived students' membership ends at the later of their joining date and archive-update date. The old schema has no earlier transfer history, so it cannot reconstruct transfers that were never stored.

Existing attendance rows keep IDs, statuses, dates and timestamps. Their `session_id` remains NULL and a generated `legacy_date` enforces the original one-mark-per-student/day rule. Session rows have a separate unique `(student_id, session_id)` constraint. V6 removes only the old conflicting day index; it does not delete attendance. Legacy rows are counted as recorded sessions, never assigned a fabricated subject or inferred absent roster.

Existing progress notes keep text, category, IDs, owner and timestamps. Migration sets a generic title and activity date from the original creation timestamp. Scores remain NULL and are excluded from scored totals.

All new tables have foreign keys and relevant teacher/student/classroom/subject/date indexes. Application services validate ownership for supplied references. Soft archive retains history. A student's roll number remains reserved while archived. Restore validates the roll and classroom, and creates a new membership interval.

## Transactions and storage

Bulk attendance is a single transaction. Student row locks serialize membership changes, leave approvals and attachment-count checks. Approved-leave overlap checks use locking reads to observe committed changes under InnoDB repeatable-read isolation. Upload-count reads also lock current rows. The database preserves the original attendance status when a leave decision changes.

The storage journal is written in a separate transaction before object upload. Metadata and LIVE state commit in the outer transaction; exceptions roll that transaction back. A worker retries old WRITING/DELETE objects only after checking all metadata references. File bytes remain outside MySQL. Storage keys never appear in API responses.

Back up both database and object storage before upgrading. Never edit applied migration files or change Flyway checksums to suppress an error. Add the next numbered migration for subsequent schema changes.
