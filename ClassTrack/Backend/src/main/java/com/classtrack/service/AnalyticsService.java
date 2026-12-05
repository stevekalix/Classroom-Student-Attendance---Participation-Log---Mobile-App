package com.classtrack.service;

import static com.classtrack.mapper.AcademicMapper.fields;
import static com.classtrack.service.AcademicAccess.*;

import com.classtrack.entity.TeacherPreferences;
import com.classtrack.repository.*;
import com.classtrack.util.DateUtils;
import java.math.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalyticsService {
  private final NamedParameterJdbcTemplate jdbc;
  private final AcademicAccess access;
  private final PreferencesService preferences;
  private final StudentService students;
  private final ParticipationService participation;
  private final StudentCareService care;

  public record Filter(
      LocalDate startDate,
      LocalDate endDate,
      Long studentId,
      Long classroomId,
      Long subjectId,
      String status,
      String category,
      String department,
      String semester) {
    public Filter student(Long id) {
      return new Filter(
          startDate, endDate, id, classroomId, subjectId, status, category, department, semester);
    }

    public Filter classroom(Long id) {
      return new Filter(
          startDate, endDate, studentId, id, subjectId, status, category, department, semester);
    }
  }

  private Map<String, Object> params(Filter f) {
    range(f.startDate(), f.endDate());
    access.scope(f.studentId(), f.classroomId(), f.subjectId());
    require(
        f.status() == null || Set.of("PRESENT", "ABSENT", "LATE", "UNMARKED").contains(f.status()),
        "Invalid attendance status");
    if (f.category() != null) com.classtrack.enums.NoteCategory.valueOf(f.category());
    return fields(
        "teacher",
        access.teacherId(),
        "start",
        f.startDate(),
        "end",
        f.endDate().isAfter(DateUtils.today()) ? DateUtils.today() : f.endDate(),
        "student",
        f.studentId(),
        "classroom",
        f.classroomId(),
        "subject",
        f.subjectId(),
        "status",
        f.status(),
        "category",
        f.category(),
        "department",
        f.department(),
        "semester",
        f.semester());
  }

  // Eligibility is session-based. Membership end dates are exclusive; legacy marks remain a
  // recorded session of their own, with no fabricated unmarked roster or invented subjects.
  private static final String FACTS =
      """
WITH eligible AS (
 SELECT DISTINCT s.id student_id,se.id session_id,se.session_date day,se.classroom_id,se.subject_id
 FROM attendance_sessions se JOIN classroom_memberships m ON m.classroom_id=se.classroom_id
  AND m.start_date<=se.session_date AND (m.end_date IS NULL OR m.end_date>se.session_date)
 JOIN students s ON s.id=m.student_id AND s.teacher_id=se.teacher_id
 WHERE se.teacher_id=:teacher AND se.session_date BETWEEN :start AND :end
 UNION
 SELECT a.student_id,se.id,se.session_date,a.classroom_id,se.subject_id FROM attendance a
  JOIN attendance_sessions se ON se.id=a.session_id JOIN students s ON s.id=a.student_id
  WHERE s.teacher_id=:teacher AND se.teacher_id=:teacher AND se.session_date BETWEEN :start AND :end
), facts AS (
 SELECT e.*,a.status,EXISTS(SELECT 1 FROM leave_requests l WHERE l.student_id=e.student_id AND l.teacher_id=:teacher
  AND l.status='APPROVED' AND e.day BETWEEN l.start_date AND l.end_date) on_leave
 FROM eligible e LEFT JOIN attendance a ON a.student_id=e.student_id AND a.session_id=e.session_id
 UNION ALL
 SELECT a.student_id,NULL,a.attendance_date,a.classroom_id,NULL,a.status,
  EXISTS(SELECT 1 FROM leave_requests l WHERE l.student_id=a.student_id AND l.teacher_id=:teacher AND l.status='APPROVED' AND a.attendance_date BETWEEN l.start_date AND l.end_date)
 FROM attendance a JOIN students s ON s.id=a.student_id WHERE s.teacher_id=:teacher AND a.session_id IS NULL AND a.attendance_date BETWEEN :start AND :end
), selected AS (
 SELECT f.* FROM facts f JOIN students st ON st.id=f.student_id LEFT JOIN classrooms c ON c.id=f.classroom_id
 WHERE (:student IS NULL OR f.student_id=:student) AND (:classroom IS NULL OR f.classroom_id=:classroom)
  AND (:subject IS NULL OR f.subject_id=:subject) AND (:department IS NULL OR c.department=:department)
  AND (:semester IS NULL OR c.semester=:semester) AND (:status IS NULL OR COALESCE(f.status,'UNMARKED')=:status)
)
""";
  private static final String COUNTS =
      """
COUNT(*) totalEligibleSessions,COALESCE(SUM(status IS NOT NULL),0) totalMarkedSessions,
COALESCE(SUM(status='PRESENT'),0) present,COALESCE(SUM(status='ABSENT'),0) absent,COALESCE(SUM(status='LATE'),0) late,
COALESCE(SUM(on_leave),0) approvedLeave,COALESCE(SUM(status IS NULL),0) unmarked,
COALESCE(SUM(status IS NOT NULL AND NOT on_leave),0) nonLeaveMarked,
COALESCE(SUM(status IN ('PRESENT','LATE') AND NOT on_leave),0) nonLeaveCredit
""";

  private static long count(Map<String, Object> m, String key) {
    Object v = m.get(key);
    return v == null ? 0 : ((Number) v).longValue();
  }

  public static BigDecimal percent(BigDecimal numerator, BigDecimal denominator) {
    return denominator.signum() == 0
        ? BigDecimal.ZERO.setScale(2)
        : numerator.multiply(BigDecimal.valueOf(100)).divide(denominator, 2, RoundingMode.HALF_UP);
  }

  public static String classification(BigDecimal value, boolean hasData) {
    if (!hasData) return "NO_DATA";
    return value.compareTo(BigDecimal.valueOf(90)) >= 0
        ? "EXCELLENT"
        : value.compareTo(BigDecimal.valueOf(75)) >= 0
            ? "GOOD"
            : value.compareTo(BigDecimal.valueOf(60)) >= 0 ? "NEEDS_IMPROVEMENT" : "CRITICAL";
  }

  public static Map<String, Object> attendanceScore(Map<String, Object> raw, TeacherPreferences p) {
    var result = new LinkedHashMap<>(raw);
    long marked = count(raw, "totalMarkedSessions"),
        leave = count(raw, "approvedLeave"),
        denominator = count(raw, "nonLeaveMarked"),
        credit = count(raw, "nonLeaveCredit");
    if (!p.getLeavePolicy().equals("EXCLUDE")) denominator += leave;
    if (p.getLeavePolicy().equals("CREDIT")) credit += leave;
    BigDecimal percentage =
        marked == 0
            ? BigDecimal.ZERO.setScale(2)
            : percent(BigDecimal.valueOf(credit), BigDecimal.valueOf(denominator));
    result.remove("nonLeaveMarked");
    result.remove("nonLeaveCredit");
    result.put("calculationSessions", denominator);
    result.put("attendancePercentage", percentage);
    result.put("scoreOutOf100", percentage);
    result.put(
        "attendanceScore",
        percentage
            .multiply(p.getMaximumScore())
            .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
    result.put("maximumScore", p.getMaximumScore());
    result.put("leavePolicy", p.getLeavePolicy());
    result.put("status", classification(percentage, marked > 0 && denominator > 0));
    result.put(
        "lowAttendance",
        marked > 0 && denominator > 0 && percentage.compareTo(p.getMinimumAttendance()) < 0);
    return result;
  }

  public Map<String, Object> attendance(Filter f) {
    var p = params(f);
    var result =
        attendanceScore(
            jdbc.queryForMap(FACTS + "SELECT " + COUNTS + " FROM selected", p),
            preferences.current());
    result.putAll(
        fields(
            "studentId",
            f.studentId(),
            "classroomId",
            f.classroomId(),
            "subjectId",
            f.subjectId(),
            "startDate",
            f.startDate(),
            "endDate",
            f.endDate()));
    result.put("subjectWise", attendanceGroups(f, "subject_id"));
    result.put("trends", attendanceGroups(f, "DATE_FORMAT(day,'%Y-%m')"));
    result.put("daily", attendanceGroups(f, "day"));
    return result;
  }

  private List<Map<String, Object>> attendanceGroups(Filter f, String group) {
    var pref = preferences.current();
    var rows =
        jdbc
            .queryForList(
                FACTS
                    + "SELECT "
                    + group
                    + " groupKey,"
                    + COUNTS
                    + " FROM selected GROUP BY "
                    + group
                    + " ORDER BY "
                    + group,
                params(f))
            .stream()
            .map(r -> attendanceScore(r, pref))
            .toList();
    return labelGroups(rows, group);
  }

  private static final String PARTICIPATIONS =
      """
FROM progress_notes n LEFT JOIN classrooms c ON c.id=n.classroom_id
WHERE n.teacher_id=:teacher AND n.archived=0 AND n.activity_date BETWEEN :start AND :end
AND (:student IS NULL OR n.student_id=:student) AND (:classroom IS NULL OR n.classroom_id=:classroom)
AND (:subject IS NULL OR n.subject_id=:subject) AND (:category IS NULL OR n.category=:category)
AND (:department IS NULL OR c.department=:department) AND (:semester IS NULL OR c.semester=:semester)
""";
  private static final String PARTICIPATION_COUNTS =
      "COUNT(*) totalActivities,COUNT(n.maximum_marks)"
          + " scoredActivities,COALESCE(SUM(n.marks_obtained),0)"
          + " marksObtained,COALESCE(SUM(n.maximum_marks),0) maximumMarks ";

  private Map<String, Object> participationScore(Map<String, Object> raw) {
    var result = new LinkedHashMap<>(raw);
    BigDecimal max = new BigDecimal(raw.get("maximumMarks").toString()),
        marks = new BigDecimal(raw.get("marksObtained").toString());
    BigDecimal score = percent(marks, max);
    result.put("participationPercentage", score);
    result.put("status", classification(score, max.signum() > 0));
    return result;
  }

  public Map<String, Object> participation(Filter f) {
    var result =
        participationScore(
            jdbc.queryForMap("SELECT " + PARTICIPATION_COUNTS + PARTICIPATIONS, params(f)));
    result.put("categoryWise", participationGroups(f, "n.category"));
    result.put("subjectWise", participationGroups(f, "n.subject_id"));
    result.put("trends", participationGroups(f, "DATE_FORMAT(n.activity_date,'%Y-%m')"));
    return result;
  }

  private List<Map<String, Object>> participationGroups(Filter f, String group) {
    return labelGroups(
        jdbc
            .queryForList(
                "SELECT "
                    + group
                    + " groupKey,"
                    + PARTICIPATION_COUNTS
                    + PARTICIPATIONS
                    + " GROUP BY "
                    + group
                    + " ORDER BY "
                    + group,
                params(f))
            .stream()
            .map(this::participationScore)
            .toList(),
        group);
  }

  private List<Map<String, Object>> labelGroups(List<Map<String, Object>> rows, String group) {
    String table =
        group.endsWith("subject_id")
            ? "subjects"
            : group.equals("classroom_id") ? "classrooms" : null;
    if (table != null) {
      var names = new HashMap<Long, String>();
      jdbc.queryForList(
              "SELECT id,name FROM " + table + " WHERE teacher_id=:teacher",
              Map.of("teacher", access.teacherId()))
          .forEach(r -> names.put(((Number) r.get("id")).longValue(), (String) r.get("name")));
      rows.forEach(
          r ->
              r.put(
                  "groupName",
                  r.get("groupKey") == null
                      ? "Legacy / unassigned"
                      : names.get(count(r, "groupKey"))));
    }
    return rows;
  }

  public Map<String, Object> performance(Filter f) {
    var a = attendance(f);
    var p = participation(f);
    return performance(a, p, preferences.current());
  }

  private Map<String, Object> performance(
      Map<String, Object> a, Map<String, Object> p, TeacherPreferences pref) {
    boolean complete = !a.get("status").equals("NO_DATA") && !p.get("status").equals("NO_DATA");
    BigDecimal score =
        complete
            ? ((BigDecimal) a.get("attendancePercentage"))
                .multiply(pref.getAttendanceWeight())
                .add(
                    ((BigDecimal) p.get("participationPercentage"))
                        .multiply(pref.getParticipationWeight()))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
            : null;
    return fields(
        "attendance",
        a,
        "participation",
        p,
        "overallScore",
        score,
        "status",
        complete ? classification(score, true) : "INCOMPLETE",
        "attendanceWeight",
        pref.getAttendanceWeight(),
        "participationWeight",
        pref.getParticipationWeight());
  }

  public Map<String, Object> studentSummary(Long id, Filter f) {
    access.student(id);
    var result = performance(f.student(id));
    result.put("student", students.get(id));
    result.put("startDate", f.startDate());
    result.put("endDate", f.endDate());
    result.put("recentFeedback", care.feedback(id, f.startDate(), f.endDate(), null, 0, 5));
    result.put("recentLeaves", care.leaves(id, f.startDate(), f.endDate(), null, 0, 5));
    return result;
  }

  public List<Map<String, Object>> rankings(Filter f) {
    var a = attendanceGroups(f, "student_id");
    var p = participationGroups(f, "n.student_id");
    var pref = preferences.current();
    var byAttendance = new HashMap<Long, Map<String, Object>>();
    var byParticipation = new HashMap<Long, Map<String, Object>>();
    a.forEach(x -> byAttendance.put(count(x, "groupKey"), x));
    p.forEach(x -> byParticipation.put(count(x, "groupKey"), x));
    var roster =
        jdbc.queryForList(
            "SELECT s.id,s.full_name fullName,s.roll_id rollId FROM students s LEFT JOIN classrooms"
                + " c ON c.id=s.classroom_id WHERE s.teacher_id=:teacher AND s.is_active=1 AND"
                + " (:student IS NULL OR s.id=:student) AND (:classroom IS NULL OR"
                + " s.classroom_id=:classroom) AND (:department IS NULL OR"
                + " c.department=:department) AND (:semester IS NULL OR c.semester=:semester) AND"
                + " (:subject IS NULL OR s.classroom_id=(SELECT classroom_id FROM subjects WHERE"
                + " id=:subject AND teacher_id=:teacher))",
            params(f));
    var emptyA =
        attendanceScore(
            fields(
                "totalMarkedSessions",
                0,
                "nonLeaveMarked",
                0,
                "nonLeaveCredit",
                0,
                "approvedLeave",
                0),
            pref);
    var emptyP =
        participationScore(fields("marksObtained", 0, "maximumMarks", 0, "scoredActivities", 0));
    for (var s : roster) {
      long id = count(s, "id");
      s.putAll(
          performance(
              byAttendance.getOrDefault(id, emptyA),
              byParticipation.getOrDefault(id, emptyP),
              pref));
    }
    roster.sort(
        (x, y) -> {
          BigDecimal xs = (BigDecimal) x.get("overallScore"),
              ys = (BigDecimal) y.get("overallScore");
          return xs == null ? (ys == null ? 0 : 1) : ys == null ? -1 : ys.compareTo(xs);
        });
    return roster;
  }

  public Map<String, Object> dashboard(Filter f) {
    var result = performance(f);
    var ranks = rankings(f);
    var params = params(f);
    result.put("totalActiveStudents", ranks.size());
    result.put(
        "totalClassrooms",
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM classrooms c WHERE c.teacher_id=:teacher AND c.active=1 AND"
                + " (:classroom IS NULL OR c.id=:classroom) AND (:department IS NULL OR"
                + " c.department=:department) AND (:semester IS NULL OR c.semester=:semester)",
            params,
            Long.class));
    result.put(
        "totalSubjects",
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM subjects s JOIN classrooms c ON c.id=s.classroom_id WHERE"
                + " s.teacher_id=:teacher AND s.active=1 AND (:classroom IS NULL OR"
                + " c.id=:classroom) AND (:subject IS NULL OR s.id=:subject) AND (:department IS"
                + " NULL OR c.department=:department) AND (:semester IS NULL OR"
                + " c.semester=:semester)",
            params,
            Long.class));
    result.put(
        "today",
        attendance(
            new Filter(
                DateUtils.today(),
                DateUtils.today(),
                f.studentId(),
                f.classroomId(),
                f.subjectId(),
                null,
                null,
                f.department(),
                f.semester())));
    result.put("pendingLeaveRequests", care.reportLeaves(f, "PENDING", 0, 1).totalElements());
    result.put(
        "topStudents",
        ranks.stream().filter(r -> r.get("overallScore") != null).limit(10).toList());
    result.put(
        "lowAttendance",
        ranks.stream()
            .filter(
                r -> Boolean.TRUE.equals(((Map<?, ?>) r.get("attendance")).get("lowAttendance")))
            .toList());
    result.put(
        "lowParticipation",
        ranks.stream()
            .filter(
                r -> {
                  var p = (Map<?, ?>) r.get("participation");
                  return !p.get("status").equals("NO_DATA")
                      && ((BigDecimal) p.get("participationPercentage"))
                              .compareTo(BigDecimal.valueOf(60))
                          < 0;
                })
            .toList());
    result.put(
        "recentActivities",
        participation.list(
            f.studentId(),
            f.classroomId(),
            f.subjectId(),
            f.startDate(),
            f.endDate(),
            null,
            null,
            0,
            5));
    result.put("recentFeedback", care.reportFeedback(f, 0, 5));
    result.put("classroomComparison", attendanceGroups(f, "classroom_id"));
    return result;
  }

  public List<Map<String, Object>> participationRanking(Filter f) {
    return rankings(f).stream()
        .filter(r -> !((Map<?, ?>) r.get("participation")).get("status").equals("NO_DATA"))
        .sorted(
            (a, b) ->
                ((BigDecimal) ((Map<?, ?>) b.get("participation")).get("participationPercentage"))
                    .compareTo(
                        (BigDecimal)
                            ((Map<?, ?>) a.get("participation")).get("participationPercentage")))
        .toList();
  }
}
