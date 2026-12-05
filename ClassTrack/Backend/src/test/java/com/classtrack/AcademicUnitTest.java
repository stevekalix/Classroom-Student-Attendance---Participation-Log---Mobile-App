package com.classtrack;

import static org.junit.jupiter.api.Assertions.*;

import com.classtrack.entity.TeacherPreferences;
import com.classtrack.service.AnalyticsService;
import com.classtrack.service.ReportService;
import com.classtrack.service.storage.UploadValidator;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class AcademicUnitTest {
  @Test
  void attendanceExampleAndClassification() {
    var score =
        AnalyticsService.attendanceScore(
            Map.of(
                "totalMarkedSessions",
                25,
                "nonLeaveMarked",
                25,
                "nonLeaveCredit",
                22,
                "approvedLeave",
                0),
            new TeacherPreferences());
    assertEquals(new BigDecimal("88.00"), score.get("attendancePercentage"));
    assertEquals(new BigDecimal("8.80"), score.get("attendanceScore"));
    assertEquals("GOOD", score.get("status"));
    assertEquals("EXCELLENT", AnalyticsService.classification(BigDecimal.valueOf(90), true));
    assertEquals("GOOD", AnalyticsService.classification(BigDecimal.valueOf(75), true));
    assertEquals(
        "NEEDS_IMPROVEMENT", AnalyticsService.classification(BigDecimal.valueOf(60), true));
    assertEquals("NO_DATA", AnalyticsService.classification(BigDecimal.ZERO, false));
  }

  @Test
  void csvEscapingAndFormulaNeutralization() {
    assertEquals("\"'=SUM(A1)\"", ReportService.csvCell("=SUM(A1)"));
    assertEquals("\"'  @cmd\"", ReportService.csvCell("  @cmd"));
    assertEquals("\"a,\"\"b\"\"\nline\"", ReportService.csvCell("a,\"b\"\nline"));
  }

  @Test
  void uploadRejectsTraversalSpoofingExecutablesAndOversize() throws Exception {
    var validator = new UploadValidator("10B", "pdf,txt,png");
    for (var file :
        new MockMultipartFile[] {
          new MockMultipartFile("files", "../a.txt", "text/plain", "ok".getBytes()),
          new MockMultipartFile("files", "a.exe", "application/octet-stream", "MZ".getBytes()),
          new MockMultipartFile("files", "a.pdf", "application/pdf", "fake".getBytes()),
          new MockMultipartFile("files", "a.txt", "text/plain", new byte[11])
        })
      assertThrows(com.classtrack.exception.ApiException.class, () -> validator.validate(file));
    assertEquals(
        "text/plain",
        validator
            .validate(new MockMultipartFile("files", "a.txt", "text/plain", "notes".getBytes()))
            .mime());
  }
}
