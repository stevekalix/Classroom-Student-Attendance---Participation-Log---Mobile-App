# ClassTrack 2.0 implementation inventory

Implemented in the existing backend and Xcode projects. No remote push or deployment was performed.

## Features

- Classroom and subject CRUD/archive, classroom restore, historical membership transfers/removals.
- Enhanced student contact/academic fields, private photo, archive/restore, search, filters and attendance sorting.
- Unique period-based sessions, enrollment-at-date rosters, explicit bulk marks and atomic rollback; legacy daily APIs retained.
- Inclusive backend attendance scoring, unmarked counts, leave policies, thresholds, scalable marks and monthly/subject breakdowns.
- Participation categories, nullable scores, search/edit/archive, aggregate marks and participation ranking.
- Authenticated multipart uploads, metadata, secure downloads/deletion, allowlist/signature/ZIP validation, local and S3 storage, durable orphan cleanup.
- Student 360, individual feedback, leave documents/decisions and locked overlap prevention.
- Configurable 60/40 combined performance, incomplete-data handling, filtered dashboard and Swift Charts.
- Multi-page PDF and formula-protected UTF-8 CSV exports, iOS preview and sharing.
- Five navigation tabs, date presets, paginated histories, system file/photo/camera integration, upload progress/retry and profile/scoring settings.
- Existing JWT, Keychain, biometrics and OTP recovery retained; profile-name update, password change and logout revocation added.
- Backend/iOS CI workflow, configuration examples, API documentation and Postman requests.

## Database and APIs

One new migration: [V6__classroom_participation_platform.sql](../Backend/src/main/resources/db/migration/V6__classroom_participation_platform.sql). V1–V5 were not edited. Existing rows are retained and migration preservation is integration-tested. [Database design](DatabaseDesign.md).

Endpoint families: `/classrooms`, `/subjects`, `/attendance/sessions`, `/attendance/summary`, `/participations`, `/attachments`, `/feedback`, `/leaves`, `/leave-attachments`, `/preferences`, `/analytics`, `/reports`, `/students/{id}/summary`, `/students/{id}/restore`, `/students/{id}/photo`, `/auth/profile`, `/auth/change-password`, `/auth/logout`. Existing endpoints remain. Full methods, bodies and filters are in [API documentation](API-Documentation.md), with examples in [Postman](ClassTrack.postman_collection.json).

## Verification

- Java 21 `mvnw.cmd verify`: passed, executable `Backend/target/classtrack-1.0.0.jar` built.
- 31 backend tests: all passed, no failures/errors/skips, isolated MySQL 8.0.42.
- V5→V6 preservation, concurrent approvals, private files, rollback, scoring, reports and existing authentication covered.
- Changed Swift syntax, Xcode references, plists and Postman JSON checked.
- Native iOS build/XCTest/UI execution was not possible on Windows. Live-backend UI tests and a macOS CI job are supplied but not executed here.

## Configuration and running

Set Java 21, MySQL database credentials and `JWT_SECRET`, then run `ClassTrack/Backend/mvnw.cmd spring-boot:run` from the backend directory. Set SMTP for OTP delivery. Development storage defaults to `./storage`; production requires a private persistent S3-compatible bucket and credentials. AppSail port is read from `X_ZOHO_CATALYST_LISTEN_PORT` unless PORT is set. Open the existing Xcode project on macOS, configure API_BASE_URL, select an iPhone and run. [Backend setup](../Backend/README.md#classtrack-20-configuration), [iOS setup](../Frontend/README.md), [test commands](Testing.md).

## Remaining verification and implementation constraints

- Native iOS type checking, simulator/device tests and actual system-picker behavior require macOS/Xcode; syntax checks alone do not establish a successful iOS build.
- Cloud storage and AppSail deployment/redeployment have not been exercised with real credentials. The cloud adapter targets S3-compatible storage; a native Catalyst Stratus OAuth adapter is not supplied.
- Profile editing changes the teacher name. Changing the sign-in email requires a verification flow and is rejected.
- Default PDF fonts have limited glyph coverage; configure REPORT_FONT_PATH for other scripts. Exports execute synchronously and assemble the selected report in memory.
- Historical classroom transfers predating V6 cannot be reconstructed from the old schema. Legacy attendance has no subject. Feedback/leave classroom report scope uses the current roster; attendance/participation preserve classroom history.
- Roster attendance sorting uses lifetime recorded attendance, while report scores apply the selected range and leave policy. The iOS picker enforces the default 20 MB limit; increase its limit too if changing the server's maximum.
- The authentication IP limiter remains process-local. The user's pre-existing edit to AuthRateLimitFilter.java was preserved and is excluded from the modified-file inventory below.

## Newly created files (61)

- [.github/workflows/verify.yml](../../.github/workflows/verify.yml)
- [Backend\src\main\java\com\classtrack\controller\AcademicController.java](../Backend/src/main/java/com/classtrack/controller/AcademicController.java)
- [Backend\src\main\java\com\classtrack\controller\AnalyticsController.java](../Backend/src/main/java/com/classtrack/controller/AnalyticsController.java)
- [Backend\src\main\java\com\classtrack\controller\AttachmentController.java](../Backend/src/main/java/com/classtrack/controller/AttachmentController.java)
- [Backend\src\main\java\com\classtrack\controller\ParticipationController.java](../Backend/src/main/java/com/classtrack/controller/ParticipationController.java)
- [Backend\src\main\java\com\classtrack\controller\ReportController.java](../Backend/src/main/java/com/classtrack/controller/ReportController.java)
- [Backend\src\main\java\com\classtrack\controller\StudentCareController.java](../Backend/src/main/java/com/classtrack/controller/StudentCareController.java)
- [Backend\src\main\java\com\classtrack\controller\StudentLifecycleController.java](../Backend/src/main/java/com/classtrack/controller/StudentLifecycleController.java)
- [Backend\src\main\java\com\classtrack\dto\request\AcademicRequests.java](../Backend/src/main/java/com/classtrack/dto/request/AcademicRequests.java)
- [Backend\src\main\java\com\classtrack\dto\request\ReportFilter.java](../Backend/src/main/java/com/classtrack/dto/request/ReportFilter.java)
- [Backend\src\main\java\com\classtrack\entity\AttendanceSession.java](../Backend/src/main/java/com/classtrack/entity/AttendanceSession.java)
- [Backend\src\main\java\com\classtrack\entity\Classroom.java](../Backend/src/main/java/com/classtrack/entity/Classroom.java)
- [Backend\src\main\java\com\classtrack\entity\ClassroomMembership.java](../Backend/src/main/java/com/classtrack/entity/ClassroomMembership.java)
- [Backend\src\main\java\com\classtrack\entity\LeaveAttachment.java](../Backend/src/main/java/com/classtrack/entity/LeaveAttachment.java)
- [Backend\src\main\java\com\classtrack\entity\LeaveRequest.java](../Backend/src/main/java/com/classtrack/entity/LeaveRequest.java)
- [Backend\src\main\java\com\classtrack\entity\ParticipationAttachment.java](../Backend/src/main/java/com/classtrack/entity/ParticipationAttachment.java)
- [Backend\src\main\java\com\classtrack\entity\Subject.java](../Backend/src/main/java/com/classtrack/entity/Subject.java)
- [Backend\src\main\java\com\classtrack\entity\TeacherFeedback.java](../Backend/src/main/java/com/classtrack/entity/TeacherFeedback.java)
- [Backend\src\main\java\com\classtrack\entity\TeacherPreferences.java](../Backend/src/main/java/com/classtrack/entity/TeacherPreferences.java)
- [Backend\src\main\java\com\classtrack\mapper\AcademicMapper.java](../Backend/src/main/java/com/classtrack/mapper/AcademicMapper.java)
- [Backend\src\main\java\com\classtrack\repository\AttendanceSessionRepository.java](../Backend/src/main/java/com/classtrack/repository/AttendanceSessionRepository.java)
- [Backend\src\main\java\com\classtrack\repository\ClassroomMembershipRepository.java](../Backend/src/main/java/com/classtrack/repository/ClassroomMembershipRepository.java)
- [Backend\src\main\java\com\classtrack\repository\ClassroomRepository.java](../Backend/src/main/java/com/classtrack/repository/ClassroomRepository.java)
- [Backend\src\main\java\com\classtrack\repository\LeaveRequestRepository.java](../Backend/src/main/java/com/classtrack/repository/LeaveRequestRepository.java)
- [Backend\src\main\java\com\classtrack\repository\SubjectRepository.java](../Backend/src/main/java/com/classtrack/repository/SubjectRepository.java)
- [Backend\src\main\java\com\classtrack\repository\TeacherFeedbackRepository.java](../Backend/src/main/java/com/classtrack/repository/TeacherFeedbackRepository.java)
- [Backend\src\main\java\com\classtrack\repository\TeacherPreferencesRepository.java](../Backend/src/main/java/com/classtrack/repository/TeacherPreferencesRepository.java)
- [Backend\src\main\java\com\classtrack\service\AcademicAccess.java](../Backend/src/main/java/com/classtrack/service/AcademicAccess.java)
- [Backend\src\main\java\com\classtrack\service\AnalyticsService.java](../Backend/src/main/java/com/classtrack/service/AnalyticsService.java)
- [Backend\src\main\java\com\classtrack\service\AttachmentService.java](../Backend/src/main/java/com/classtrack/service/AttachmentService.java)
- [Backend\src\main\java\com\classtrack\service\ClassroomService.java](../Backend/src/main/java/com/classtrack/service/ClassroomService.java)
- [Backend\src\main\java\com\classtrack\service\ParticipationService.java](../Backend/src/main/java/com/classtrack/service/ParticipationService.java)
- [Backend\src\main\java\com\classtrack\service\PreferencesService.java](../Backend/src/main/java/com/classtrack/service/PreferencesService.java)
- [Backend\src\main\java\com\classtrack\service\ReportService.java](../Backend/src/main/java/com/classtrack/service/ReportService.java)
- [Backend\src\main\java\com\classtrack\service\SessionAttendanceService.java](../Backend/src/main/java/com/classtrack/service/SessionAttendanceService.java)
- [Backend\src\main\java\com\classtrack\service\StudentCareService.java](../Backend/src/main/java/com/classtrack/service/StudentCareService.java)
- [Backend\src\main\java\com\classtrack\service\StudentLifecycleService.java](../Backend/src/main/java/com/classtrack/service/StudentLifecycleService.java)
- [Backend\src\main\java\com\classtrack\service\storage\FileStorageService.java](../Backend/src/main/java/com/classtrack/service/storage/FileStorageService.java)
- [Backend\src\main\java\com\classtrack\service\storage\LocalFileStorageService.java](../Backend/src/main/java/com/classtrack/service/storage/LocalFileStorageService.java)
- [Backend\src\main\java\com\classtrack\service\storage\S3FileStorageService.java](../Backend/src/main/java/com/classtrack/service/storage/S3FileStorageService.java)
- [Backend\src\main\java\com\classtrack\service\storage\StorageCleanup.java](../Backend/src/main/java/com/classtrack/service/storage/StorageCleanup.java)
- [Backend\src\main\java\com\classtrack\service\storage\StorageJournal.java](../Backend/src/main/java/com/classtrack/service/storage/StorageJournal.java)
- [Backend\src\main\java\com\classtrack\service\storage\UploadValidator.java](../Backend/src/main/java/com/classtrack/service/storage/UploadValidator.java)
- [Backend\src\main\resources\db\migration\V6__classroom_participation_platform.sql](../Backend/src/main/resources/db/migration/V6__classroom_participation_platform.sql)
- [Backend\src\test\java\com\classtrack\AcademicIntegrationTest.java](../Backend/src/test/java/com/classtrack/AcademicIntegrationTest.java)
- [Backend\src\test\java\com\classtrack\AcademicUnitTest.java](../Backend/src/test/java/com/classtrack/AcademicUnitTest.java)
- [Backend\src\test\java\com\classtrack\MigrationUpgradeTest.java](../Backend/src/test/java/com/classtrack/MigrationUpgradeTest.java)
- [Documentation\Implementation-Inventory.md](../Documentation/Implementation-Inventory.md)
- [Frontend\ClassTrack\Components\AcademicComponents.swift](../Frontend/ClassTrack/Components/AcademicComponents.swift)
- [Frontend\ClassTrack\Features\Academics\ViewModels\AcademicViewModels.swift](../Frontend/ClassTrack/Features/Academics/ViewModels/AcademicViewModels.swift)
- [Frontend\ClassTrack\Features\Academics\ViewModels\AttachmentViewModel.swift](../Frontend/ClassTrack/Features/Academics/ViewModels/AttachmentViewModel.swift)
- [Frontend\ClassTrack\Features\Academics\ViewModels\SessionAttendanceViewModel.swift](../Frontend/ClassTrack/Features/Academics/ViewModels/SessionAttendanceViewModel.swift)
- [Frontend\ClassTrack\Features\Academics\Views\AcademicSettingsView.swift](../Frontend/ClassTrack/Features/Academics/Views/AcademicSettingsView.swift)
- [Frontend\ClassTrack\Features\Academics\Views\ActivityViews.swift](../Frontend/ClassTrack/Features/Academics/Views/ActivityViews.swift)
- [Frontend\ClassTrack\Features\Academics\Views\AttachmentViews.swift](../Frontend/ClassTrack/Features/Academics/Views/AttachmentViews.swift)
- [Frontend\ClassTrack\Features\Academics\Views\ClassroomViews.swift](../Frontend/ClassTrack/Features/Academics/Views/ClassroomViews.swift)
- [Frontend\ClassTrack\Features\Academics\Views\PerformanceViews.swift](../Frontend/ClassTrack/Features/Academics/Views/PerformanceViews.swift)
- [Frontend\ClassTrack\Features\Academics\Views\ReportViews.swift](../Frontend/ClassTrack/Features/Academics/Views/ReportViews.swift)
- [Frontend\ClassTrack\Features\Academics\Views\SessionAttendanceView.swift](../Frontend/ClassTrack/Features/Academics/Views/SessionAttendanceView.swift)
- [Frontend\ClassTrack\Models\AcademicModels.swift](../Frontend/ClassTrack/Models/AcademicModels.swift)
- [Frontend\ClassTrack\Services\AcademicService.swift](../Frontend/ClassTrack/Services/AcademicService.swift)

## Modified files (52)

- [.gitignore](../../.gitignore)
- [.gitignore](../.gitignore)
- [Backend\.env.example](../Backend/.env.example)
- [Backend\Dockerfile](../Backend/Dockerfile)
- [Backend\README.md](../Backend/README.md)
- [Backend\compose.yaml](../Backend/compose.yaml)
- [Backend\pom.xml](../Backend/pom.xml)
- [Backend\src\main\java\com\classtrack\ClassTrackApplication.java](../Backend/src/main/java/com/classtrack/ClassTrackApplication.java)
- [Backend\src\main\java\com\classtrack\controller\AttendanceController.java](../Backend/src/main/java/com/classtrack/controller/AttendanceController.java)
- [Backend\src\main\java\com\classtrack\controller\StudentController.java](../Backend/src/main/java/com/classtrack/controller/StudentController.java)
- [Backend\src\main\java\com\classtrack\dto\request\StudentRequest.java](../Backend/src/main/java/com/classtrack/dto/request/StudentRequest.java)
- [Backend\src\main\java\com\classtrack\dto\response\StudentResponse.java](../Backend/src/main/java/com/classtrack/dto/response/StudentResponse.java)
- [Backend\src\main\java\com\classtrack\entity\Attendance.java](../Backend/src/main/java/com/classtrack/entity/Attendance.java)
- [Backend\src\main\java\com\classtrack\entity\ProgressNote.java](../Backend/src/main/java/com/classtrack/entity/ProgressNote.java)
- [Backend\src\main\java\com\classtrack\entity\Student.java](../Backend/src/main/java/com/classtrack/entity/Student.java)
- [Backend\src\main\java\com\classtrack\enums\NoteCategory.java](../Backend/src/main/java/com/classtrack/enums/NoteCategory.java)
- [Backend\src\main\java\com\classtrack\exception\GlobalExceptionHandler.java](../Backend/src/main/java/com/classtrack/exception/GlobalExceptionHandler.java)
- [Backend\src\main\java\com\classtrack\mapper\StudentMapper.java](../Backend/src/main/java/com/classtrack/mapper/StudentMapper.java)
- [Backend\src\main\java\com\classtrack\repository\AttendanceRepository.java](../Backend/src/main/java/com/classtrack/repository/AttendanceRepository.java)
- [Backend\src\main\java\com\classtrack\repository\NoteRepository.java](../Backend/src/main/java/com/classtrack/repository/NoteRepository.java)
- [Backend\src\main\java\com\classtrack\repository\StudentRepository.java](../Backend/src/main/java/com/classtrack/repository/StudentRepository.java)
- [Backend\src\main\java\com\classtrack\service\StudentService.java](../Backend/src/main/java/com/classtrack/service/StudentService.java)
- [Backend\src\main\java\com\classtrack\service\impl\AttendanceServiceImpl.java](../Backend/src/main/java/com/classtrack/service/impl/AttendanceServiceImpl.java)
- [Backend\src\main\java\com\classtrack\service\impl\DashboardServiceImpl.java](../Backend/src/main/java/com/classtrack/service/impl/DashboardServiceImpl.java)
- [Backend\src\main\java\com\classtrack\service\impl\NoteServiceImpl.java](../Backend/src/main/java/com/classtrack/service/impl/NoteServiceImpl.java)
- [Backend\src\main\java\com\classtrack\service\impl\StudentServiceImpl.java](../Backend/src/main/java/com/classtrack/service/impl/StudentServiceImpl.java)
- [Backend\src\main\resources\application-prod.properties](../Backend/src/main/resources/application-prod.properties)
- [Backend\src\main\resources\application.properties](../Backend/src/main/resources/application.properties)
- [Backend\src\test\java\com\classtrack\IsolatedMySqlTest.java](../Backend/src/test/java/com/classtrack/IsolatedMySqlTest.java)
- [Backend\src\test\java\com\classtrack\ServiceUnitTest.java](../Backend/src/test/java/com/classtrack/ServiceUnitTest.java)
- [Documentation\API-Documentation.md](../Documentation/API-Documentation.md)
- [Documentation\Architecture.md](../Documentation/Architecture.md)
- [Documentation\ClassTrack.postman_collection.json](../Documentation/ClassTrack.postman_collection.json)
- [Documentation\DatabaseDesign.md](../Documentation/DatabaseDesign.md)
- [Documentation\Testing.md](../Documentation/Testing.md)
- [Documentation\Troubleshooting.md](../Documentation/Troubleshooting.md)
- [Frontend\ClassTrack.xcodeproj\project.pbxproj](../Frontend/ClassTrack.xcodeproj/project.pbxproj)
- [Frontend\ClassTrack\App\MainTabView.swift](../Frontend/ClassTrack/App/MainTabView.swift)
- [Frontend\ClassTrack\Core\Network\APIClient.swift](../Frontend/ClassTrack/Core/Network/APIClient.swift)
- [Frontend\ClassTrack\Features\Settings\Views\SettingsView.swift](../Frontend/ClassTrack/Features/Settings/Views/SettingsView.swift)
- [Frontend\ClassTrack\Features\Students\Models\StudentFormModels.swift](../Frontend/ClassTrack/Features/Students/Models/StudentFormModels.swift)
- [Frontend\ClassTrack\Features\Students\Views\AddStudentView.swift](../Frontend/ClassTrack/Features/Students/Views/AddStudentView.swift)
- [Frontend\ClassTrack\Features\Students\Views\StudentFilterView.swift](../Frontend/ClassTrack/Features/Students/Views/StudentFilterView.swift)
- [Frontend\ClassTrack\Features\Students\Views\StudentListView.swift](../Frontend/ClassTrack/Features/Students/Views/StudentListView.swift)
- [Frontend\ClassTrack\Models\ProgressNote.swift](../Frontend/ClassTrack/Models/ProgressNote.swift)
- [Frontend\ClassTrack\Models\Student.swift](../Frontend/ClassTrack/Models/Student.swift)
- [Frontend\ClassTrackTests\ClassTrackTests.swift](../Frontend/ClassTrackTests/ClassTrackTests.swift)
- [Frontend\ClassTrackUITests\ClassTrackUITests.swift](../Frontend/ClassTrackUITests/ClassTrackUITests.swift)
- [Frontend\Config\Info-Debug.plist](../Frontend/Config/Info-Debug.plist)
- [Frontend\Config\Info-Release.plist](../Frontend/Config/Info-Release.plist)
- [Frontend\README.md](../Frontend/README.md)
- [README.md](../../README.md)
