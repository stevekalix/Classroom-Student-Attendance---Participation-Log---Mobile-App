package com.classtrack.service;

import static com.classtrack.service.AcademicAccess.require;

import com.classtrack.dto.response.PageResponse;
import com.classtrack.service.AnalyticsService.Filter;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.function.IntFunction;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {
  private final AcademicAccess access;
  private final AnalyticsService analytics;
  private final SessionAttendanceService attendance;
  private final ParticipationService participation;
  private final StudentCareService care;

  @Value("${app.reports.font-path:}")
  private String fontPath;

  public record Table(String title, List<String> headers, List<List<String>> rows) {}

  private List<Map<String, Object>> collect(IntFunction<PageResponse<Map<String, Object>>> load) {
    var rows = new ArrayList<Map<String, Object>>();
    int page = 0;
    PageResponse<Map<String, Object>> result;
    do {
      result = load.apply(page++);
      rows.addAll(result.content());
    } while (page < result.totalPages());
    return rows;
  }

  private Table table(String title, List<Map<String, Object>> data, String... keys) {
    return new Table(
        title,
        Arrays.asList(keys),
        data.stream()
            .map(r -> Arrays.stream(keys).map(k -> Objects.toString(r.get(k), "")).toList())
            .toList());
  }

  public List<Table> tables(String type, Filter f) {
    require(
        Set.of(
                "attendance",
                "participation",
                "feedback",
                "leave",
                "performance",
                "low-attendance",
                "student")
            .contains(type),
        "Unknown report type");
    access.scope(f.studentId(), f.classroomId(), f.subjectId());
    AcademicAccess.range(f.startDate(), f.endDate());
    var result = new ArrayList<Table>();
    result.add(
        new Table(
            "Report details",
            List.of("Field", "Value"),
            List.of(
                List.of("Application", "ClassTrack"),
                List.of("Teacher", access.teacher().getFullName()),
                List.of("Date range", f.startDate() + " to " + f.endDate()),
                List.of("Generated", Instant.now().toString()),
                List.of(
                    "Classroom",
                    f.classroomId() == null ? "All" : access.classroom(f.classroomId()).getName()),
                List.of(
                    "Student",
                    f.studentId() == null
                        ? "All"
                        : access.student(f.studentId()).getFullName()
                            + " / "
                            + access.student(f.studentId()).getRollId()))));
    if (Set.of("attendance", "student").contains(type)) {
      result.add(summary("Attendance summary", analytics.attendance(f)));
      result.add(
          table(
              "Attendance",
              collect(
                  p ->
                      attendance.history(
                          f.studentId(),
                          f.classroomId(),
                          f.subjectId(),
                          null,
                          f.startDate(),
                          f.endDate(),
                          f.status(),
                          p,
                          100)),
              "studentName",
              "rollId",
              "attendanceDate",
              "sessionId",
              "subjectId",
              "status"));
    }
    if (Set.of("participation", "student").contains(type)) {
      result.add(summary("Participation summary", analytics.participation(f)));
      result.add(
          table(
              "Participation",
              collect(
                  p ->
                      participation.list(
                          f.studentId(),
                          f.classroomId(),
                          f.subjectId(),
                          f.startDate(),
                          f.endDate(),
                          f.category(),
                          null,
                          p,
                          100)),
              "studentName",
              "activityDate",
              "title",
              "category",
              "marksObtained",
              "maximumMarks",
              "feedback"));
    }
    if (Set.of("feedback", "student").contains(type))
      result.add(
          table(
              "Feedback",
              collect(p -> care.reportFeedback(f, p, 100)),
              "studentName",
              "feedbackDate",
              "category",
              "title",
              "description",
              "rating"));
    if (Set.of("leave", "student").contains(type))
      result.add(
          table(
              "Leave",
              collect(p -> care.reportLeaves(f, null, p, 100)),
              "studentName",
              "startDate",
              "endDate",
              "leaveType",
              "reason",
              "status",
              "remarks"));
    if (type.equals("student")) {
      var s = access.student(f.studentId());
      result.add(
          new Table(
              "Student information",
              List.of("Field", "Value"),
              List.of(
                  List.of("Name", s.getFullName()),
                  List.of("Roll number", s.getRollId()),
                  List.of("Department", Objects.toString(s.getDepartment(), "")),
                  List.of("Section", Objects.toString(s.getSection(), "")),
                  List.of("Email", Objects.toString(s.getEmail(), "")),
                  List.of("Phone", Objects.toString(s.getPhone(), "")))));
      result.add(summary("Performance", analytics.performance(f)));
    }
    if (type.equals("performance") || type.equals("low-attendance")) {
      var ranks = analytics.rankings(f);
      if (type.equals("low-attendance"))
        ranks =
            ranks.stream()
                .filter(
                    r ->
                        Boolean.TRUE.equals(((Map<?, ?>) r.get("attendance")).get("lowAttendance")))
                .toList();
      result.add(
          table("Student performance", ranks, "fullName", "rollId", "overallScore", "status"));
    }
    return result;
  }

  private Table summary(String title, Map<String, Object> data) {
    return new Table(
        title,
        List.of("Metric", "Value"),
        data.entrySet().stream()
            .filter(e -> !(e.getValue() instanceof Map) && !(e.getValue() instanceof List))
            .map(e -> List.of(e.getKey(), Objects.toString(e.getValue(), "")))
            .toList());
  }

  public static String csvCell(String value) {
    String trimmed = value.stripLeading();
    if (!trimmed.isEmpty()
        && ("=+-@".indexOf(trimmed.charAt(0)) >= 0
            || value.charAt(0) == '\t'
            || value.charAt(0) == '\r'
            || value.charAt(0) == '\n')) value = "'" + value;
    return "\"" + value.replace("\"", "\"\"") + "\"";
  }

  public byte[] csv(String type, Filter f) {
    var text = new StringBuilder("\uFEFF");
    for (var table : tables(type, f)) {
      text.append(csvCell(table.title())).append("\r\n");
      text.append(String.join(",", table.headers().stream().map(ReportService::csvCell).toList()))
          .append("\r\n");
      for (var row : table.rows())
        text.append(String.join(",", row.stream().map(ReportService::csvCell).toList()))
            .append("\r\n");
      text.append("\r\n");
    }
    return text.toString().getBytes(StandardCharsets.UTF_8);
  }

  public byte[] pdf(String type, Filter f) throws IOException {
    try (var document = new PDDocument();
        var bytes = new ByteArrayOutputStream()) {
      PDFont font =
          fontPath.isBlank()
              ? new PDType1Font(Standard14Fonts.FontName.HELVETICA)
              : PDType0Font.load(document, new File(fontPath));
      var writer = new PdfTableWriter(document, font);
      for (var table : tables(type, f)) writer.table(table);
      writer.close();
      for (int i = 0; i < document.getNumberOfPages(); i++)
        try (var stream =
            new PDPageContentStream(
                document, document.getPage(i), PDPageContentStream.AppendMode.APPEND, true)) {
          stream.beginText();
          stream.setFont(font, 9);
          stream.newLineAtOffset(36, 20);
          stream.showText("ClassTrack | Page " + (i + 1) + " of " + document.getNumberOfPages());
          stream.endText();
        }
      document.save(bytes);
      return bytes.toByteArray();
    }
  }

  private static final class PdfTableWriter implements AutoCloseable {
    final PDDocument document;
    final PDFont font;
    PDPageContentStream stream;
    float y;
    List<String> headers;
    float width;

    PdfTableWriter(PDDocument document, PDFont font) throws IOException {
      this.document = document;
      this.font = font;
      page();
    }

    void page() throws IOException {
      if (stream != null) stream.close();
      var page = new PDPage(PDRectangle.A4);
      document.addPage(page);
      stream = new PDPageContentStream(document, page);
      y = 800;
    }

    String supported(String text) {
      var out = new StringBuilder();
      text.codePoints()
          .forEach(
              c -> {
                String s = new String(Character.toChars(c));
                try {
                  font.encode(s);
                  out.append(s);
                } catch (Exception e) {
                  out.append("?");
                }
              });
      return out.toString();
    }

    List<String> wrap(String text, float width) throws IOException {
      var lines = new ArrayList<String>();
      StringBuilder line = new StringBuilder();
      for (char c : supported(text).toCharArray()) {
        if (c == '\n' || font.getStringWidth(line.toString() + c) / 1000 * 8 > width - 8) {
          lines.add(line.toString());
          line.setLength(0);
        }
        if (c != '\n' && c != '\r') line.append(c);
      }
      lines.add(line.toString());
      return lines;
    }

    void text(String text, float x, float at, float size) throws IOException {
      stream.beginText();
      stream.setFont(font, size);
      stream.newLineAtOffset(x, at);
      stream.showText(supported(text));
      stream.endText();
    }

    void table(Table table) throws IOException {
      headers = table.headers();
      width = 523f / headers.size();
      if (y < 110) page();
      text(table.title(), 36, y, 13);
      y -= 22;
      row(headers, true);
      for (var row : table.rows()) row(row, false);
      y -= 18;
    }

    void row(List<String> cells, boolean header) throws IOException {
      var wrapped = new ArrayList<List<String>>();
      int lines = 1;
      for (var cell : cells) {
        var w = wrap(cell, width);
        wrapped.add(w);
        lines = Math.max(lines, w.size());
      }
      for (int line = 0; line < lines; line++) {
        if (y < 52) {
          page();
          if (!header) row(headers, true);
        }
        for (int col = 0; col < cells.size(); col++) {
          float x = 36 + col * width;
          stream.setStrokingColor(0.8f);
          stream.addRect(x, y - 4, width, 14);
          stream.stroke();
          if (line < wrapped.get(col).size()) text(wrapped.get(col).get(line), x + 4, y, 8);
        }
        y -= 14;
      }
    }

    public void close() throws IOException {
      if (stream != null) stream.close();
    }
  }
}
