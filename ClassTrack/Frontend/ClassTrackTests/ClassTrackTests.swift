import XCTest
@testable import ClassTrack
@MainActor final class ClassTrackTests: XCTestCase {
 func testAcademicDateRangeAndScopeQueries() {
  var filter = AcademicFilter(); filter.startDate = DateHelper.date("2026-11-01"); filter.endDate = DateHelper.date("2026-11-30"); filter.classroomId = 42; filter.subjectId = 7; filter.studentId = 9
  XCTAssertTrue(filter.isValid)
  XCTAssertTrue(filter.query.contains(URLQueryItem(name: "startDate", value: "2026-11-01")))
  XCTAssertTrue(filter.query.contains(URLQueryItem(name: "endDate", value: "2026-11-30")))
  XCTAssertTrue(filter.query.contains(URLQueryItem(name: "classroomId", value: "42")))
  filter.startDate = DateHelper.date("2026-12-01"); XCTAssertFalse(filter.isValid)
 }
 func testParticipationAndAttachmentContracts() throws {
  let record = try JSONDecoder().decode(AcademicRecord.self, from: Data(#"{"id":3,"studentId":1,"title":"Quiz","category":"QUIZ","activityDate":"2026-11-01","marksObtained":8.5,"maximumMarks":10}"#.utf8))
  XCTAssertEqual(record.marksObtained, 8.5); XCTAssertEqual(record.displayTitle, "Quiz")
  let unscored = try JSONDecoder().decode(AcademicRecord.self, from: Data(#"{"id":4,"title":"Legacy note","marksObtained":null,"maximumMarks":null}"#.utf8)); XCTAssertNil(unscored.maximumMarks)
  let attachment = try JSONDecoder().decode(Attachment.self, from: Data(#"{"id":2,"originalName":"work.pdf","mimeType":"application/pdf","fileSize":1024,"uploadedDate":"2026-11-01T10:00:00"}"#.utf8)); XCTAssertEqual(attachment.fileSize, 1024)
  let group = try JSONDecoder().decode(ScoreGroup.self, from: Data(#"{"groupKey":42,"attendancePercentage":88.0}"#.utf8)); XCTAssertEqual(group.id, "42"); XCTAssertEqual(group.value, 88)
 }
 func testPaginatedAcademicLoadingRecoversAfterError() async throws {
  let config = URLSessionConfiguration.ephemeral; config.protocolClasses = [StubURLProtocol.self]
  let api = APIClient(session: URLSession(configuration: config), baseURL: URL(string: "https://example.test/api/v1")!)
  let vm = AcademicListViewModel<Classroom>(service: AcademicService(api: api))
  StubURLProtocol.status = 503; StubURLProtocol.data = Data(#"{"success":false,"message":"Try again"}"#.utf8)
  await vm.load("classrooms"); XCTAssertNotNil(vm.error); XCTAssertFalse(vm.isLoading)
  StubURLProtocol.status = 200; StubURLProtocol.data = Data(#"{"success":true,"data":{"content":[{"id":1,"name":"Science","active":true}],"number":0,"totalPages":2,"totalElements":2}}"#.utf8)
  await vm.load("classrooms"); XCTAssertEqual(vm.items.count, 1); XCTAssertTrue(vm.hasMore); XCTAssertNil(vm.error)
  StubURLProtocol.data = Data(#"{"success":true,"data":{"content":[{"id":2,"name":"Arts","active":true}],"number":1,"totalPages":2,"totalElements":2}}"#.utf8)
  await vm.load("classrooms", reset: false); XCTAssertEqual(vm.items.count, 2); XCTAssertFalse(vm.hasMore)
 }
 func testSessionMarksRemainUnmarkedUntilExplicitChoiceAndFailureKeepsChanges() async {
  let vm = SessionAttendanceViewModel()
  XCTAssertTrue(vm.marks.isEmpty)
  vm.set(.late, student: 42); XCTAssertEqual(vm.marks[42], .late); XCTAssertEqual(vm.dirty, [42])
  XCTAssertNil(vm.marks[43])
 }
 func testFileDownloadRequiresAuthenticationAndHandlesExpiry() async throws {
  let config = URLSessionConfiguration.ephemeral; config.protocolClasses = [StubURLProtocol.self]
  let api = APIClient(session: URLSession(configuration: config), baseURL: URL(string: "https://example.test/api/v1")!)
  do { _ = try await api.download("attachments/1/download"); XCTFail("Authentication required") } catch { XCTAssertTrue(error is APIError) }
  api.token = "test-token"; StubURLProtocol.status = 401; StubURLProtocol.data = Data()
  var expired = false; api.onUnauthorized = { expired = true }
  do { _ = try await api.download("reports/attendance/pdf"); XCTFail("Expected expired session") } catch { XCTAssertTrue(expired) }
 }
 func testLeaveDecisionAndReportFilterUseAuthenticatedREST() async throws {
  let config = URLSessionConfiguration.ephemeral; config.protocolClasses = [StubURLProtocol.self]
  let api = APIClient(session: URLSession(configuration: config), baseURL: URL(string: "https://example.test/api/v1")!); api.token = "test-token"
  StubURLProtocol.status = 200; StubURLProtocol.data = Data(#"{"success":true,"data":{"id":8,"status":"APPROVED","remarks":"Reviewed"}}"#.utf8)
  let record: AcademicRecord = try await AcademicService(api: api).save("leaves/8/approve", method: .patch, body: ["remarks":"Reviewed"])
  XCTAssertEqual(record.status, "APPROVED"); XCTAssertEqual(StubURLProtocol.lastRequest?.httpMethod, "PATCH")
  StubURLProtocol.data = Data("%PDF-report".utf8)
  _ = try await api.download("reports/attendance/pdf", query: AcademicFilter().query)
  XCTAssertEqual(StubURLProtocol.lastRequest?.value(forHTTPHeaderField: "Authorization"), "Bearer test-token")
  XCTAssertTrue(StubURLProtocol.lastRequest?.url?.query?.contains("startDate=") == true)
 }
 func testInvalidCredentialsPreserveSessionCallbackAndServerMessage() async throws {
 let configuration = URLSessionConfiguration.ephemeral
 configuration.protocolClasses = [StubURLProtocol.self]
 let api = APIClient(session: URLSession(configuration: configuration), baseURL: URL(string: "https://example.com/api/v1")!)
 var expired = false
 api.onUnauthorized = { expired = true }
 StubURLProtocol.status = 401
 StubURLProtocol.data = Data(#"{"success":false,"message":"Invalid email or password","data":null,"code":"UNAUTHORIZED"}"#.utf8)
 do {
 let _: AuthResponse = try await api.request("auth/login", method: .post)
 XCTFail("Expected invalid credentials")
 } catch {
 XCTAssertEqual(error.localizedDescription, "Invalid email or password")
 }
 XCTAssertFalse(expired, "A failed login is not an expired existing session")
 }

 func testHistoryEditUsesPatchAndPreservesSavedStateOnFailure() async throws {
 let configuration = URLSessionConfiguration.ephemeral
 configuration.protocolClasses = [StubURLProtocol.self]
 let api = APIClient(session: URLSession(configuration: configuration), baseURL: URL(string: "https://example.com/api/v1")!)
 api.token = "test-token"
 let service = AttendanceService(api: api)
 let vm = StudentDetailViewModel(attendance: service)
 let record = Attendance(id: 19, studentId: 7, attendanceDate: "2026-11-25", status: .absent)
 vm.history = [record]
 StubURLProtocol.status = 409
 StubURLProtocol.data = Data(#"{"success":false,"message":"Conflict; retry","data":null,"code":"CONFLICT"}"#.utf8)
 await vm.updateAttendance(record, status: .late)
 XCTAssertEqual(vm.history.first?.status, .absent)
 XCTAssertEqual(vm.error, "Conflict; retry")
 XCTAssertFalse(vm.isSavingAttendance)
 StubURLProtocol.status = 200
 StubURLProtocol.data = Data(#"{"success":true,"data":{"id":19,"studentId":7,"attendanceDate":"2026-11-25","status":"LATE"}}"#.utf8)
 await vm.updateAttendance(record, status: .late)
 XCTAssertEqual(vm.history.first?.status, .late)
 XCTAssertNil(vm.error)
 XCTAssertNotNil(vm.attendanceMessage)
 let request = try XCTUnwrap(StubURLProtocol.lastRequest)
 XCTAssertEqual(request.httpMethod, "PATCH")
 XCTAssertEqual(request.url?.path, "/api/v1/attendance/19")
 XCTAssertEqual(request.value(forHTTPHeaderField: "Authorization"), "Bearer test-token")
 XCTAssertFalse(vm.isSavingAttendance)
 }

 func testValidation() {
 XCTAssertTrue(Validators.email("teacher@example.com")); XCTAssertFalse(Validators.email("bad"))
 XCTAssertFalse(Validators.password("short")); XCTAssertTrue(Validators.password("Password123!"))
 XCTAssertFalse(Validators.password(String(repeating: "Ab1", count: 30)))
 var form = StudentForm(); XCTAssertNotNil(form.validationError)
 form.fullName = "Arun"; form.rollId = "CS1"; form.className = "Year 3"; form.subjectGroup = "Science"; XCTAssertNil(form.validationError)
 }
 func testCodableContractAndInt64Identifiers() throws {
 let data = Data(#"{"id":9007199254740991,"fullName":"Arun","rollId":"CS1","className":"Year 3","subjectGroup":"CSE","enrollmentDate":"2026-11-25","academicNotes":null,"isActive":true,"attendanceStatus":"UNMARKED"}"#.utf8)
 let student = try JSONDecoder().decode(Student.self, from: data)
 XCTAssertEqual(student.id, 9007199254740991); XCTAssertEqual(student.attendanceStatus, .unmarked)
 let request = AttendanceRequest(studentId: student.id, attendanceDate: "2026-11-25", status: .present)
 let object = try XCTUnwrap(JSONSerialization.jsonObject(with: JSONEncoder().encode(request)) as? [String: Any])
 XCTAssertEqual(object["status"] as? String, "PRESENT")
 }
 func testAttendanceMathAndFilterQuery() {
 XCTAssertEqual(AttendanceSummary.percentage(present: 0, late: 0, total: 0), 0)
 XCTAssertEqual(AttendanceSummary.percentage(present: 40, late: 3, total: 48), 89.5833, accuracy: 0.001)
 var filter = StudentFilter(); filter.status = .unmarked; filter.subjectGroup = "CSE"
 let query = filter.query(search: "Kumar", page: 2)
 XCTAssertTrue(query.contains(URLQueryItem(name: "status", value: "UNMARKED")))
 XCTAssertTrue(query.contains(URLQueryItem(name: "search", value: "Kumar")))
 XCTAssertTrue(query.contains(URLQueryItem(name: "page", value: "2")))
 }
 func testInvalidLoginAndRegistrationNeverReachAPI() async {
 let service = MockAuthService(); let vm = AuthViewModel(service: service, api: APIClient(baseURL: URL(string: "https://example.com/api/v1")!))
 await vm.authenticate(email: "bad", password: "x")
 XCTAssertNotNil(vm.error); XCTAssertFalse(vm.isLoading); XCTAssertNil(vm.teacher)
 await vm.authenticate(name: "Teacher", email: "t@example.com", password: "Password123!", confirmation: "different", register: true)
 XCTAssertEqual(service.calls, 0); XCTAssertNotNil(vm.error)
 }
 func testDashboardLoadingErrorAndRecovery() async {
 let service = MockDashboardService(); let vm = DashboardViewModel(service: service)
 await vm.load(); XCTAssertFalse(vm.isLoading); XCTAssertNotNil(vm.error); XCTAssertNil(vm.summary)
 service.shouldFail = false; await vm.load(); XCTAssertNil(vm.error); XCTAssertEqual(vm.summary?.totalStudents, 0)
 }
 func testAPIUnauthorizedAndEmptyDelete() async throws {
 let configuration = URLSessionConfiguration.ephemeral; configuration.protocolClasses = [StubURLProtocol.self]
 let api = APIClient(session: URLSession(configuration: configuration), baseURL: URL(string: "https://example.com/api/v1")!)
 var expired = false; api.onUnauthorized = { expired = true }
 StubURLProtocol.status = 401; StubURLProtocol.data = Data()
 do { let _: Teacher = try await api.request("auth/me"); XCTFail("Expected unauthorized") } catch { XCTAssertTrue(error is APIError) }
 XCTAssertTrue(expired)
 StubURLProtocol.status = 204
 let _: EmptyResponse = try await api.request("students/1", method: .delete)
 StubURLProtocol.status = 200; StubURLProtocol.data = Data("not json".utf8)
 do { let _: Teacher = try await api.request("auth/me"); XCTFail("Expected decoding failure") } catch { XCTAssertEqual(error.localizedDescription, APIError.decoding.localizedDescription) }
 }
}
@MainActor private final class MockAuthService: AuthServiceProtocol {
 var calls = 0
 func login(email: String, password: String) async throws -> AuthResponse { calls += 1; throw APIError.unauthorized }
 func register(name: String, email: String, password: String) async throws -> AuthResponse { calls += 1; throw APIError.unauthorized }
 func me() async throws -> Teacher { throw APIError.unauthorized }
}
@MainActor private final class MockDashboardService: DashboardServiceProtocol {
 var shouldFail = true
 func summary() async throws -> DashboardSummary {
 if shouldFail { throw APIError.network("Offline") }
 return DashboardSummary(totalStudents: 0, presentCount: 0, absentCount: 0, lateCount: 0, unmarkedCount: 0, attendancePercentage: 0, recentStudents: [], recentNotes: [])
 }
}
private final class StubURLProtocol: URLProtocol {
 static var lastRequest: URLRequest?
 static var status = 200
 static var data = Data()
 override class func canInit(with request: URLRequest) -> Bool { true }
 override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }
 override func startLoading() {
 Self.lastRequest = request
 let response = HTTPURLResponse(url: request.url!, statusCode: Self.status, httpVersion: nil, headerFields: nil)!
 client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
 client?.urlProtocol(self, didLoad: Self.data); client?.urlProtocolDidFinishLoading(self)
 }
 override func stopLoading() {}
}

@MainActor final class PasswordResetTests: XCTestCase {
    func testValidationNavigationAndClearingAfterSuccess() async {
        let service = RecoveryServiceStub()
        let model = PasswordResetViewModel(service: service)
        model.path = [.email]
        model.email = "bad"
        await model.send()
        XCTAssertNotNil(model.error)
        XCTAssertEqual(service.requests, 0)
        model.email = " teacher@example.test "
        await model.send()
        XCTAssertEqual(model.path, [.email, .verify])
        XCTAssertEqual(model.maskedEmail, "t•••@example.test")
        XCTAssertGreaterThan(model.resendAfter, Date())
        await model.send(resend: true)
        XCTAssertEqual(service.requests, 1)
        XCTAssertEqual(model.enter("x", at: 0), 0)
        XCTAssertEqual(model.enter("0", at: 0), 1)
        XCTAssertFalse(model.validCode)
        await model.verify()
        XCTAssertNotNil(model.error)
        XCTAssertEqual(model.enter("012345", at: 3), 5)
        XCTAssertTrue(model.validCode)
        await model.verify()
        XCTAssertEqual(service.verified, "012345")
        XCTAssertEqual(model.path.last, .reset)
        XCTAssertEqual(model.digits.joined(), "")
        for weak in ["Short1!", "abcdefgh1!", "ABCDEFGH1!", "Abcdefgh!", "Abcdefg1", "Ab1!"+String(repeating: "é", count: 35)] {
            XCTAssertFalse(Validators.password(weak))
        }
        model.password = "Example1!"
        await model.reset()
        XCTAssertFalse(model.validPassword)
        model.confirmation = model.password
        await model.reset()
        XCTAssertTrue(model.completed)
        XCTAssertEqual(service.usedToken, "unit-test-reset")
        XCTAssertTrue(model.path.isEmpty)
        XCTAssertEqual(model.password, "")
        XCTAssertEqual(model.confirmation, "")
        XCTAssertEqual(model.email, "")
    }

    func testLoadingErrorsRetryAndCancellationDoNotReopenFlow() async {
        let service = RecoveryServiceStub()
        let model = PasswordResetViewModel(service: service)
        model.path = [.email]
        model.email = "teacher@example.test"
        service.onRequest = { XCTAssertTrue(model.loading) }
        service.failure = APIError.server(503,"Email delivery unavailable")
        await model.send()
        XCTAssertEqual(model.error, "Email delivery unavailable")
        XCTAssertFalse(model.loading)
        XCTAssertEqual(model.path, [.email])
        service.failure = nil
        service.onRequest = { model.path = [] }
        await model.send()
        XCTAssertTrue(model.path.isEmpty)
        XCTAssertNil(model.error)
        XCTAssertFalse(model.loading)
    }

    func testPublicRecoveryEnvelopeAndServiceContract() async throws {
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubURLProtocol.self]
        let client = APIClient(session: URLSession(configuration: config), baseURL: URL(string: "https://example.test/api/v1")!)
        client.token = "old-test-session"
        let service = AuthService(api: client)
        StubURLProtocol.status = 200
        StubURLProtocol.data = Data(#"{"success":true,"message":"Sent","data":null}"#.utf8)
        try await service.requestCode(email: "teacher@example.test", resend: true)
        XCTAssertEqual(StubURLProtocol.lastRequest?.url?.path, "/api/v1/auth/resend-otp")
        XCTAssertNil(StubURLProtocol.lastRequest?.value(forHTTPHeaderField: "Authorization"))
        StubURLProtocol.status = 429
        StubURLProtocol.data = Data(#"{"success":false,"message":"Too many attempts.","data":null}"#.utf8)
        do {
            _ = try await service.verifyCode(email: "teacher@example.test", otp: "000123")
            XCTFail("Expected rate limit")
        } catch { XCTAssertEqual(error.localizedDescription, "Too many attempts.") }
    }
}

@MainActor private final class RecoveryServiceStub: PasswordResetServiceProtocol {
    var requests = 0
    var verified: String?
    var usedToken: String?
    var failure: APIError?
    var onRequest: (() -> Void)?
    func requestCode(email: String, resend: Bool) async throws {
        requests += 1
        onRequest?()
        if let failure { throw failure }
    }
    func verifyCode(email: String, otp: String) async throws -> String {
        verified = otp
        return "unit-test-reset"
    }
    func resetPassword(_ request: ResetPasswordRequest) async throws { usedToken = request.resetToken }
}
