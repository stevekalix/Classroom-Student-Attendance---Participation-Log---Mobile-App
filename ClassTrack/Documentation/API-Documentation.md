# ClassTrack 2.0 API

Base path: `/api/v1`. Private endpoints require `Authorization: Bearer <JWT>`. Cross-teacher resource IDs return 404. JSON responses use `{"success":true,"data":...}`; errors use `{"success":false,"message":"...","code":"..."}`. Deletes commonly return 204 with no body. Files return binary responses, with private/no-store caching and safe Content-Disposition headers.

Pagination: `page=0&size=20` (maximum size 100), returning `content`, `number`, `totalPages`, `totalElements`. Histories use pages; summary responses are consolidated. A missing/expired/revoked JWT returns 401.

## Authentication and preferences

Existing registration, login, `/auth/me`, forgot-password, resend-otp, verify-otp and reset-password endpoints are unchanged. Added:

| Method | Path | Body / result |
|---|---|---|
| PUT | `/auth/profile` | `fullName`, current `email`; updates name, returns teacher |
| POST | `/auth/change-password` | `currentPassword`, `newPassword`; invalidates all current JWTs |
| POST | `/auth/logout` | Invalidates all current JWTs for the teacher |
| GET / PUT | `/preferences` | Minimum attendance, weights, score maximum, leave policy, semester dates |

```json
{"minimumAttendance":75,"attendanceWeight":60,"participationWeight":40,"maximumScore":10,"leavePolicy":"EXCLUDE","semesterStart":"2026-07-01","semesterEnd":"2026-12-31"}
```

Weights must total 100. Leave policies: `EXCLUDE`, `ABSENCE`, `CREDIT`. Semester dates must both be present or both absent. Email changes require a verification flow and are intentionally rejected by the profile endpoint.

## Students, classrooms and subjects

| Method | Path | Behavior |
|---|---|---|
| GET / POST | `/students` | Paged roster / create |
| GET / PUT / PATCH / DELETE | `/students/{id}` | Read / update / legacy update / archive |
| PATCH | `/students/{id}/restore` | Validate and restore archived student |
| GET | `/students/{id}/summary` | Student 360: personal info, date-range scores, performance and recent care histories |
| POST / GET | `/students/{id}/photo` | Multipart `file` upload / authenticated download |
| GET / POST | `/classrooms` | Paged list / create |
| GET / PUT / DELETE | `/classrooms/{id}` | Read / update / archive |
| PATCH | `/classrooms/{id}/restore` | Restore classroom |
| GET / POST | `/classrooms/{id}/students` | Current paged roster / assign or transfer |
| DELETE | `/classrooms/{id}/students/{studentId}?effectiveDate=YYYY-MM-DD` | End membership without deleting history |
| GET | `/classrooms/{id}/summary` | Scoped analytics |
| GET / POST | `/subjects` | Paged list / create |
| GET / PUT / DELETE | `/subjects/{id}` | Read / update / archive |

Roster filters: `search` (name/roll), `className`, `subjectGroup`, `classroomId`, `department`, `section`, `active`, daily attendance `status`, `date`; sorts `fullName`, `rollId`, `enrollmentDate`, `createdAt`, `attendancePercentage`. Roster attendance sorting uses lifetime recorded marks through today; policy-adjusted scores are supplied by summary APIs. Roll uniqueness includes archived students.

Student input preserves legacy names: `fullName`, `rollId`, `className`, `subjectGroup`, `enrollmentDate`, `academicNotes`; added optional `classroomId`, `email`, `phone`, `department`, `section`, `academicYear`. Enrollment date cannot be rewritten after memberships exist. Choose the membership endpoint with an explicit effective date for historical transfers.

Classroom input: `name`, optional `department`, `section`, `academicYear`, `semester`, `description`. Subject input: `classroomId`, `name`, `code`, optional `description`. Membership body: `{"studentId":1,"effectiveDate":"2026-11-01"}`. End dates are exclusive; transfer dates cannot be future dates.

## Session attendance

| Method | Path | Behavior |
|---|---|---|
| GET / POST | `/attendance/sessions` | Paged sessions / create or retrieve same classroom/date/period |
| GET | `/attendance/sessions/{id}/students` | Paged students enrolled at that date, with saved marks |
| POST | `/attendance/bulk` | Transactional session or legacy daily upsert |
| GET | `/attendance` | Paged history with student/classroom/subject/session/status/date-range filters |
| PUT / PATCH | `/attendance/{id}` | Correct status; student/date cannot change |
| GET | `/attendance/summary` | Shared range and scope aggregates |
| GET | `/attendance/student/{id}/summary` | Student range aggregates |
| GET | `/attendance/classroom/{id}/summary` | Classroom range aggregates |

```json
{"classroomId":1,"subjectId":1,"sessionDate":"2026-11-01","period":"1"}
```

```json
{"sessionId":1,"records":[{"studentId":1,"status":"PRESENT"},{"studentId":2,"status":"LATE"}]}
```

A batch accepts up to 500 explicit marks. No missing row becomes absent. Duplicate students in a batch are rejected and any invalid row rolls back the whole save. Future sessions can be scheduled, but future attendance cannot be marked. A classroom/date/period is unique across subjects; another subject at that time is rejected.

Legacy APIs remain: `POST /attendance`, `GET /attendance?date=YYYY-MM-DD`, legacy bulk `{"records":[{"studentId":1,"attendanceDate":"2026-11-01","status":"PRESENT"}]}`, `GET /students/{id}/attendance`, `GET /students/{id}/attendance/summary`, `/dashboard`. The `date` query explicitly selects the legacy daily response shape; omit `date` and use `startDate/endDate` for paginated multi-session history.

## Attendance calculation

Shared query parameters: inclusive `startDate`, `endDate`, optional `studentId`, `classroomId`, `subjectId`, attendance `status`, participation `category`, `department`, `semester`. Default range is the current UTC month through today. Invalid reversed ranges return 422. Future dates are capped at today during analytics. Status filters select the subset of attendance facts before aggregation; leave calculations retain the original status of every fact.

Without approved leave:

```text
marked = present + absent + late
percentage = (present + late) / marked * 100
scoreOutOf100 = percentage
attendanceScore = percentage / 100 * maximumScore
```

Eligibility counts scheduled sessions for the student's historical membership plus actual recorded sessions. Legacy marks count as separate recorded sessions, with no invented subject. Weekends and holidays do not create sessions or absences. `unmarked` is shown separately. `totalMarkedSessions`, `present`, `absent`, `late` always preserve raw marks.

For `EXCLUDE`, leave-covered sessions contribute neither denominator nor credit. For `ABSENCE`, each eligible approved-leave session contributes denominator but no credit. For `CREDIT`, each contributes denominator and credit. Unmarked non-leave sessions never enter the denominator. No marked attendance, or a zero calculation denominator, returns `NO_DATA`, zero percentage and zero score. `calculationSessions` explains the adjusted denominator.

```http
GET /api/v1/attendance/student/1/summary?startDate=2026-11-01&endDate=2026-11-30
```

```json
{"success":true,"data":{"studentId":1,"startDate":"2026-11-01","endDate":"2026-11-30","totalEligibleSessions":25,"totalMarkedSessions":25,"present":20,"absent":3,"late":2,"approvedLeave":0,"unmarked":0,"calculationSessions":25,"attendancePercentage":88.00,"scoreOutOf100":88.00,"attendanceScore":8.80,"maximumScore":10,"leavePolicy":"EXCLUDE","status":"GOOD","lowAttendance":false,"subjectWise":[],"trends":[],"daily":[]}}
```

Classification: Excellent â‰¥90, Good â‰¥75, Needs Improvement â‰¥60, Critical below 60, No Data with no usable marks. Percentages and scaled scores are rounded to two decimals. The teacher's minimum attendance default is 75; it controls warnings independently of the classification labels.

## Participation and attachments

| Method | Path | Behavior |
|---|---|---|
| GET / POST | `/participations` | Paged filtered records / create |
| GET / PUT / DELETE | `/participations/{id}` | Read / edit / archive |
| GET | `/participations/student/{id}` | Paged student history |
| GET | `/participations/summary` | Participation aggregates |
| GET | `/participations/student/{id}/summary` | Student scores |
| GET / POST | `/participations/{id}/attachments` | Metadata / multipart `files` |
| GET / DELETE | `/attachments/{id}/download`, `/attachments/{id}` | Original bytes / remove attachment |

Participation body:

```json
{"studentId":1,"classroomId":1,"subjectId":1,"title":"November quiz","category":"QUIZ","description":"Electricity concepts","activityDate":"2026-11-10","marksObtained":8,"maximumMarks":10,"feedback":"Good explanation"}
```

Categories: `CLASSROOM_DISCUSSION`, `ASSIGNMENT`, `QUIZ`, `PRESENTATION`, `SEMINAR`, `GROUP_DISCUSSION`, `PRACTICAL_ACTIVITY`, `PROJECT`, `HOMEWORK`, `ACHIEVEMENT`, `BEHAVIOUR`, `SPORTS`, `OTHER`; legacy `ACADEMIC_PROGRESS`, `PARTICIPATION`, `BEHAVIOR`, `GENERAL` remain valid. Old note endpoints remain available.

Both mark values must be present or both absent. Obtainedâ‰¥0, maximum>0, obtainedâ‰¤maximum. Percentage is sum(obtained)/sum(maximum)Ã—100; unscored notes do not affect it. Responses include total/scored activities, marks, percentage, status, category/subject breakdowns and monthly trends. `GET /analytics/rankings` includes student participation scores and sorts complete combined performance descending. `GET /analytics/participation-ranking` orders scored students by participation percentage.

Supported attachment extensions: PDF, JPG/JPEG, PNG, HEIC, WEBP, GIF, TIFF, DOC/DOCX, PPT/PPTX, XLS/XLSX, CSV, TXT, ZIP. Defaults:20MB/file,10/record. Multipart field is `files`, repeated for each attachment. Metadata returns `id`, `originalName`, `mimeType`, `fileSize`, `uploadedDate`. No public URL or storage key is returned.

## Feedback and leave

Feedback: `GET/POST /feedback`, `GET/PUT/DELETE /feedback/{id}`, `GET /feedback/student/{id}`. Filters: student, date range, category. Input: studentId, optional subjectId, category, title, description, optional rating1â€“5, feedbackDate. Categories: `ACADEMIC_PERFORMANCE`, `CLASSROOM_PARTICIPATION`, `BEHAVIOUR`, `DISCIPLINE`, `ATTENDANCE`, `COMMUNICATION`, `IMPROVEMENT_SUGGESTIONS`, `ACHIEVEMENT`, `GENERAL_FEEDBACK`.

Leave: `GET/POST /leaves`, `GET/PUT /leaves/{id}`, `GET /leaves/student/{id}`, `PATCH /leaves/{id}/approve`, `PATCH /leaves/{id}/reject`. Creation/edit fields: studentId, startDate, endDate, leaveType, reason. Types: `MEDICAL`, `PERSONAL`, `EMERGENCY`, `ON_DUTY`, `OTHER`. New requests are PENDING; only pending records can be edited. Decision body: `{"remarks":"Reviewed certificate"}`. Approved periods for a student cannot overlap, including concurrent approvals. Date filters select overlapping periods.

`GET/POST /leaves/{id}/attachments`, `GET /leave-attachments/{id}/download`, `DELETE /leave-attachments/{id}` use the same private attachment contract.

## Analytics and reports

`GET /analytics/dashboard`, `/analytics/low-attendance`, `/analytics/rankings`, `/analytics/student/{id}/performance`, `/analytics/classroom/{id}/performance` use the shared range/scope. Dashboard includes current roster totals, today's session counts, range scores, low-performing and top students, recent records and chart groups. Group objects provide `groupKey`, optional `groupName` and server-calculated percentages. Feedback/leave classroom report scope uses the student's current classroom because those records do not store a historical classroom snapshot.

Combined score defaults to `attendancePercentage*0.60 + participationPercentage*0.40`. Both components use the same range. Missing either component returns `overallScore:null,status:INCOMPLETE`, never an implicit zero.

Reports: `GET /reports/{type}/{format}`, where type is `attendance`, `participation`, `feedback`, `leave`, `performance`, `low-attendance`, or `student`, and format is `pdf` or `csv`. The `student` type requires studentId. Also supported: `GET /reports/student/{id}/pdf`. Daily/monthly/classroom/subject/custom attendance reports are the attendance report with corresponding date/scope filters. PDFs include headings, paged tables and page counts; CSV uses UTF-8 BOM, proper escaping and formula-prefix protection. Report downloads require JWTs. The complete student PDF contains personal data, attendance/participation, feedback and leave histories.

Typical errors:400 malformed input,401 session failure,404 foreign/missing resource,409 duplicate unique key,413 oversized multipart request,422 business validation,429 authentication rate limit,503 file or mail service unavailable. Retry transient errors; correct validation failures before resubmitting.
