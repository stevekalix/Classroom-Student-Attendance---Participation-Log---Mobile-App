package com.classtrack;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(
    properties = {
      "spring.mail.username=",
      "spring.mail.password=",
      "app.storage.local-root=target/test-storage"
    })
@AutoConfigureMockMvc
class AcademicIntegrationTest extends IsolatedMySqlTest {
  @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
  @Autowired com.classtrack.service.storage.FileStorageService storage;
  @Autowired com.classtrack.service.storage.StorageJournal journal;
  @Autowired com.classtrack.service.storage.StorageCleanup cleanup;

  @Test
  void orphanCleanupChecksReferencesBeforeDeleting() throws Exception {
    String orphan = UUID.randomUUID().toString();
    journal.begin(orphan);
    storage.put(orphan, "orphan".getBytes(), "text/plain");
    jdbc.update(
        "UPDATE storage_objects SET created_at=UTC_TIMESTAMP()-INTERVAL 2 HOUR WHERE object_key=?",
        orphan);
    cleanup.clean();
    assertThrows(java.io.IOException.class, () -> storage.get(orphan));
    long note = activity(null, null);
    mvc.perform(
            multipart("/api/v1/participations/" + note + "/attachments")
                .file(
                    new MockMultipartFile(
                        "files", "retained.txt", "text/plain", "retained".getBytes()))
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isCreated());
    String key =
        jdbc.queryForObject(
            "SELECT storage_key FROM participation_attachments WHERE participation_id=?",
            String.class,
            note);
    jdbc.update(
        "UPDATE storage_objects SET state='WRITING',created_at=UTC_TIMESTAMP()-INTERVAL 2 HOUR"
            + " WHERE object_key=?",
        key);
    cleanup.clean();
    assertEquals("retained", new String(storage.get(key)));
    assertEquals(
        "LIVE",
        jdbc.queryForObject(
            "SELECT state FROM storage_objects WHERE object_key=?", String.class, key));
  }

  @Test
  void teacherProfileAndPasswordChangesInvalidateOldTokens() throws Exception {
    String email = call("GET", "/api/v1/auth/me", token, null, 200).path("email").asString();
    assertEquals(
        "Updated teacher",
        call(
                "PUT",
                "/api/v1/auth/profile",
                token,
                Map.of("fullName", "Updated teacher", "email", email),
                200)
            .path("fullName")
            .asString());
    call(
        "POST",
        "/api/v1/auth/change-password",
        token,
        Map.of("currentPassword", "WrongPassword123!", "newPassword", "NewPassword123!"),
        422);
    call(
        "POST",
        "/api/v1/auth/change-password",
        token,
        Map.of("currentPassword", "TestPassword123!", "newPassword", "NewPassword123!"),
        204);
    call("GET", "/api/v1/auth/me", token, null, 401);
    call(
        "POST",
        "/api/v1/auth/login",
        null,
        Map.of("email", email, "password", "NewPassword123!"),
        200);
  }

  @Test
  void concurrentLeaveApprovalsCannotOverlap() throws Exception {
    var input =
        Map.of(
            "studentId",
            student,
            "startDate",
            day.toString(),
            "endDate",
            day.toString(),
            "leaveType",
            "MEDICAL",
            "reason",
            "Recovery");
    long first = call("POST", "/api/v1/leaves", token, input, 201).path("id").asLong();
    long second = call("POST", "/api/v1/leaves", token, input, 201).path("id").asLong();
    var gate = new java.util.concurrent.CountDownLatch(1);
    try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
      var tasks =
          List.of(first, second).stream()
              .map(
                  id ->
                      executor.submit(
                          () -> {
                            gate.await();
                            return mvc.perform(
                                    patch("/api/v1/leaves/" + id + "/approve")
                                        .header("Authorization", "Bearer " + token)
                                        .contentType("application/json")
                                        .content("{}"))
                                .andReturn()
                                .getResponse()
                                .getStatus();
                          }))
              .toList();
      gate.countDown();
      var statuses = new java.util.ArrayList<Integer>();
      for (var task : tasks) statuses.add(task.get(15, java.util.concurrent.TimeUnit.SECONDS));
      assertEquals(1, statuses.stream().filter(s -> s == 200).count());
      assertEquals(1, statuses.stream().filter(s -> s == 422).count());
    }
  }

  @Test
  void attachmentLimitAndLeaveDocumentsAreEnforced() throws Exception {
    long note = activity(null, null);
    var request = multipart("/api/v1/participations/" + note + "/attachments");
    request.header("Authorization", "Bearer " + token);
    for (int i = 0; i < 10; i++)
      request.file(
          new MockMultipartFile("files", "file" + i + ".txt", "text/plain", "Evidence".getBytes()));
    mvc.perform(request).andExpect(status().isCreated());
    mvc.perform(
            multipart("/api/v1/participations/" + note + "/attachments")
                .file(new MockMultipartFile("files", "extra.txt", "text/plain", "extra".getBytes()))
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isUnprocessableEntity());
    long leave =
        call(
                "POST",
                "/api/v1/leaves",
                token,
                Map.of(
                    "studentId",
                    student,
                    "startDate",
                    day.toString(),
                    "endDate",
                    day.toString(),
                    "leaveType",
                    "MEDICAL",
                    "reason",
                    "Medical leave"),
                201)
            .path("id")
            .asLong();
    mvc.perform(
            multipart("/api/v1/leaves/" + leave + "/attachments")
                .file(
                    new MockMultipartFile(
                        "files", "certificate.txt", "text/plain", "Certificate".getBytes()))
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isCreated());
    assertEquals(
        1, call("GET", "/api/v1/leaves/" + leave + "/attachments", token, null, 200).size());
    call("GET", "/api/v1/leaves/" + leave + "/attachments", other, null, 404);
  }

  @Test
  void preferencesFeedbackRosterFiltersAndLogout() throws Exception {
    call(
        "PUT",
        "/api/v1/preferences",
        token,
        Map.of(
            "minimumAttendance",
            75,
            "attendanceWeight",
            70,
            "participationWeight",
            40,
            "maximumScore",
            10,
            "leavePolicy",
            "EXCLUDE"),
        422);
    var feedback =
        call(
            "POST",
            "/api/v1/feedback",
            token,
            Map.of(
                "studentId",
                student,
                "subjectId",
                subject,
                "category",
                "ACADEMIC_PERFORMANCE",
                "title",
                "Good progress",
                "description",
                "Keep practicing",
                "rating",
                4,
                "feedbackDate",
                day.toString()),
            201);
    call("GET", "/api/v1/feedback/" + feedback.path("id").asLong(), other, null, 404);
    assertEquals(
        1,
        call("GET", "/api/v1/feedback/student/" + student + range(), token, null, 200)
            .path("totalElements")
            .asInt());
    assertEquals(
        1,
        call(
                "GET",
                "/api/v1/students?department=Science&section=A&classroomId="
                    + classroom
                    + "&sort=attendancePercentage",
                token,
                null,
                200)
            .path("totalElements")
            .asInt());
    call("POST", "/api/v1/auth/logout", token, Map.of(), 204);
    call("GET", "/api/v1/auth/me", token, null, 401);
  }

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  String token, other;
  long classroom, subject, student;
  final LocalDate day = LocalDate.now(java.time.ZoneOffset.UTC).minusDays(10);

  JsonNode call(String method, String path, String token, Object body, int status)
      throws Exception {
    var request =
        switch (method) {
          case "POST" -> post(path);
          case "PUT" -> put(path);
          case "PATCH" -> patch(path);
          case "DELETE" -> delete(path);
          default -> get(path);
        };
    request.with(
        r -> {
          r.setRemoteAddr(UUID.randomUUID().toString());
          return r;
        });
    if (token != null) request.header("Authorization", "Bearer " + token);
    if (body != null) request.contentType("application/json").content(json.writeValueAsBytes(body));
    String result =
        mvc.perform(request)
            .andExpect(status().is(status))
            .andReturn()
            .getResponse()
            .getContentAsString();
    return result.isBlank() ? json.createObjectNode() : json.readTree(result).path("data");
  }

  String register() throws Exception {
    return call(
            "POST",
            "/api/v1/auth/register",
            null,
            Map.of(
                "fullName",
                "Test teacher",
                "email",
                UUID.randomUUID() + "@example.test",
                "password",
                "TestPassword123!"),
            201)
        .path("token")
        .asString();
  }

  @BeforeEach
  void setup() throws Exception {
    token = register();
    other = register();
    classroom =
        call(
                "POST",
                "/api/v1/classrooms",
                token,
                Map.of(
                    "name",
                    "Science A",
                    "department",
                    "Science",
                    "section",
                    "A",
                    "academicYear",
                    "2026",
                    "semester",
                    "1"),
                201)
            .path("id")
            .asLong();
    subject =
        call(
                "POST",
                "/api/v1/subjects",
                token,
                Map.of("classroomId", classroom, "name", "Physics", "code", "PHY"),
                201)
            .path("id")
            .asLong();
    student =
        call(
                "POST",
                "/api/v1/students",
                token,
                Map.of(
                    "fullName",
                    "Student A",
                    "rollId",
                    "A01",
                    "className",
                    "Science A",
                    "subjectGroup",
                    "Science",
                    "enrollmentDate",
                    day.minusDays(20).toString(),
                    "classroomId",
                    classroom),
                201)
            .path("id")
            .asLong();
  }

  long session(LocalDate date, String period) throws Exception {
    return call(
            "POST",
            "/api/v1/attendance/sessions",
            token,
            Map.of(
                "classroomId",
                classroom,
                "subjectId",
                subject,
                "sessionDate",
                date.toString(),
                "period",
                period),
            201)
        .path("id")
        .asLong();
  }

  void mark(long session, String status) throws Exception {
    call(
        "POST",
        "/api/v1/attendance/bulk",
        token,
        Map.of(
            "sessionId",
            session,
            "records",
            List.of(Map.of("studentId", student, "status", status))),
        200);
  }

  String range() {
    return "?startDate=" + day + "&endDate=" + day.plusDays(2);
  }

  JsonNode score() throws Exception {
    return call(
        "GET", "/api/v1/attendance/student/" + student + "/summary" + range(), token, null, 200);
  }

  long activity(Double obtained, Double maximum) throws Exception {
    var body =
        new HashMap<String, Object>(
            Map.of(
                "studentId",
                student,
                "classroomId",
                classroom,
                "subjectId",
                subject,
                "title",
                "Quiz",
                "category",
                "QUIZ",
                "description",
                "Learning assessment",
                "activityDate",
                day.toString()));
    if (obtained != null) body.put("marksObtained", obtained);
    if (maximum != null) body.put("maximumMarks", maximum);
    return call("POST", "/api/v1/participations", token, body, 201).path("id").asLong();
  }

  @Test
  void inclusiveRangeUnmarkedLateAndFutureSessions() throws Exception {
    mark(session(day, "1"), "PRESENT");
    mark(session(day.plusDays(1), "1"), "ABSENT");
    mark(session(day.plusDays(2), "1"), "LATE");
    session(day.plusDays(2), "2");
    session(LocalDate.now().plusDays(2), "1");
    var s = score();
    assertEquals(4, s.path("totalEligibleSessions").asInt());
    assertEquals(3, s.path("totalMarkedSessions").asInt());
    assertEquals(1, s.path("unmarked").asInt());
    assertEquals(66.67, s.path("attendancePercentage").asDouble());
    assertEquals(6.67, s.path("attendanceScore").asDouble());
    assertEquals(
        1,
        call(
                "GET",
                "/api/v1/attendance/student/"
                    + student
                    + "/summary?startDate="
                    + day
                    + "&endDate="
                    + day,
                token,
                null,
                200)
            .path("totalMarkedSessions")
            .asInt());
    call(
        "GET",
        "/api/v1/attendance/summary?startDate=" + day.plusDays(1) + "&endDate=" + day,
        token,
        null,
        422);
  }

  @Test
  void noDataAndBulkRollbackAndUpsert() throws Exception {
    long se = session(day, "1");
    assertEquals("NO_DATA", score().path("status").asString());
    assertEquals(1, score().path("unmarked").asInt());
    call(
        "POST",
        "/api/v1/attendance/bulk",
        token,
        Map.of(
            "sessionId",
            se,
            "records",
            List.of(
                Map.of("studentId", student, "status", "PRESENT"),
                Map.of("studentId", 99999999, "status", "ABSENT"))),
        404);
    assertEquals(0, score().path("totalMarkedSessions").asInt());
    mark(se, "PRESENT");
    mark(se, "LATE");
    assertEquals(1, score().path("totalMarkedSessions").asInt());
    assertEquals(1, score().path("late").asInt());
  }

  @Test
  void leavePoliciesPreserveMarksAndPreventOverlap() throws Exception {
    mark(session(day, "1"), "ABSENT");
    mark(session(day.plusDays(1), "1"), "PRESENT");
    var input =
        Map.of(
            "studentId",
            student,
            "startDate",
            day.toString(),
            "endDate",
            day.toString(),
            "leaveType",
            "MEDICAL",
            "reason",
            "Recovery");
    long leave = call("POST", "/api/v1/leaves", token, input, 201).path("id").asLong();
    call(
        "PATCH", "/api/v1/leaves/" + leave + "/approve", token, Map.of("remarks", "Approved"), 200);
    assertEquals(100, score().path("attendancePercentage").asDouble());
    assertEquals(1, score().path("absent").asInt());
    assertEquals(1, score().path("approvedLeave").asInt());
    long duplicate = call("POST", "/api/v1/leaves", token, input, 201).path("id").asLong();
    call("PATCH", "/api/v1/leaves/" + duplicate + "/approve", token, Map.of(), 422);
    for (String policy : List.of("ABSENCE", "CREDIT")) {
      call(
          "PUT",
          "/api/v1/preferences",
          token,
          Map.of(
              "minimumAttendance",
              75,
              "attendanceWeight",
              60,
              "participationWeight",
              40,
              "maximumScore",
              10,
              "leavePolicy",
              policy),
          200);
      assertEquals(
          policy.equals("ABSENCE") ? 50 : 100, score().path("attendancePercentage").asDouble());
    }
  }

  @Test
  void participationScoringAndIncompletePerformance() throws Exception {
    activity(8.0, 10.0);
    activity(18.0, 20.0);
    activity(9.0, 10.0);
    activity(null, null);
    var summary =
        call(
            "GET",
            "/api/v1/participations/student/" + student + "/summary" + range(),
            token,
            null,
            200);
    assertEquals(4, summary.path("totalActivities").asInt());
    assertEquals(3, summary.path("scoredActivities").asInt());
    assertEquals(87.5, summary.path("participationPercentage").asDouble());
    assertEquals(
        "INCOMPLETE",
        call("GET", "/api/v1/students/" + student + "/summary" + range(), token, null, 200)
            .path("status")
            .asString());
    mark(session(day, "1"), "PRESENT");
    assertEquals(
        95,
        call("GET", "/api/v1/students/" + student + "/summary" + range(), token, null, 200)
            .path("overallScore")
            .asDouble());
    call(
        "POST",
        "/api/v1/participations",
        token,
        Map.of(
            "studentId",
            student,
            "title",
            "Invalid",
            "category",
            "QUIZ",
            "description",
            "Test",
            "activityDate",
            day.toString(),
            "marksObtained",
            11,
            "maximumMarks",
            10),
        422);
  }

  @Test
  void allResourceBoundariesAndArchiveRestore() throws Exception {
    long se = session(day, "1"), note = activity(null, null);
    for (String path :
        List.of(
            "/classrooms/" + classroom,
            "/subjects/" + subject,
            "/students/" + student + "/summary" + range(),
            "/participations/" + note,
            "/attendance/sessions/" + se + "/students",
            "/participations/" + note + "/attachments",
            "/attendance/classroom/" + classroom + "/summary" + range()))
      call("GET", "/api/v1" + path, other, null, 404);
    call("DELETE", "/api/v1/students/" + student, token, null, 204);
    call("PATCH", "/api/v1/students/" + student + "/restore", token, Map.of(), 200);
    assertTrue(
        call("GET", "/api/v1/students/" + student, token, null, 200).path("isActive").asBoolean());
    call("GET", "/api/v1/analytics/dashboard" + range(), token, null, 200);
  }

  @Test
  void secureAttachmentRoundTripAndReports() throws Exception {
    long note = activity(8.0, 10.0);
    var file =
        new MockMultipartFile(
            "files", "evidence.txt", "text/plain", "Supporting evidence".getBytes());
    var result =
        mvc.perform(
                multipart("/api/v1/participations/" + note + "/attachments")
                    .file(file)
                    .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andReturn();
    long id =
        json.readTree(result.getResponse().getContentAsByteArray())
            .path("data")
            .get(0)
            .path("id")
            .asLong();
    mvc.perform(
            get("/api/v1/attachments/" + id + "/download")
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(content().bytes("Supporting evidence".getBytes()));
    call("GET", "/api/v1/attachments/" + id + "/download", other, null, 404);
    mvc.perform(
            multipart("/api/v1/participations/" + note + "/attachments")
                .file(
                    new MockMultipartFile(
                        "files", "fake.pdf", "application/pdf", "not pdf".getBytes()))
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isUnprocessableEntity());
    for (String type :
        List.of(
            "attendance", "participation", "feedback", "leave", "performance", "low-attendance")) {
      var pdf =
          mvc.perform(
                  get("/api/v1/reports/" + type + "/pdf" + range())
                      .header("Authorization", "Bearer " + token))
              .andExpect(status().isOk())
              .andReturn()
              .getResponse()
              .getContentAsByteArray();
      assertEquals("%PDF", new String(pdf, 0, 4));
    }
    mvc.perform(
            get("/api/v1/reports/student/" + student + "/pdf" + range())
                .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
    call("DELETE", "/api/v1/attachments/" + id, token, null, 204);
    call("GET", "/api/v1/attachments/" + id + "/download", token, null, 404);
  }

  @Test
  void transferKeepsHistoricalEligibility() throws Exception {
    mark(session(day, "1"), "PRESENT");
    session(day.plusDays(2), "1");
    long next =
        call("POST", "/api/v1/classrooms", token, Map.of("name", "Next classroom"), 201)
            .path("id")
            .asLong();
    call(
        "POST",
        "/api/v1/classrooms/" + next + "/students",
        token,
        Map.of("studentId", student, "effectiveDate", day.plusDays(1).toString()),
        200);
    assertEquals(1, score().path("totalEligibleSessions").asInt());
    assertEquals(1, score().path("present").asInt());
  }
}
