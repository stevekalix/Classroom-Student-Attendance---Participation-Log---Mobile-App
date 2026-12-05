package com.classtrack.mapper;

import com.classtrack.entity.*;
import java.util.*;

/** Explicit wire mapping keeps lazy entities, credentials and storage keys out of responses. */
public final class AcademicMapper {
  private AcademicMapper() {}

  public static Map<String, Object> fields(Object... pairs) {
    Map<String, Object> result = new LinkedHashMap<>();
    for (int i = 0; i < pairs.length; i += 2) result.put((String) pairs[i], pairs[i + 1]);
    return result;
  }

  private static Long id(BaseEntity e) {
    return e == null ? null : e.getId();
  }

  public static Map<String, Object> classroom(Classroom c) {
    return fields(
        "id",
        c.getId(),
        "name",
        c.getName(),
        "department",
        c.getDepartment(),
        "section",
        c.getSection(),
        "academicYear",
        c.getAcademicYear(),
        "semester",
        c.getSemester(),
        "description",
        c.getDescription(),
        "active",
        c.isActive());
  }

  public static Map<String, Object> subject(Subject s) {
    return fields(
        "id",
        s.getId(),
        "classroomId",
        id(s.getClassroom()),
        "name",
        s.getName(),
        "code",
        s.getCode(),
        "description",
        s.getDescription(),
        "active",
        s.isActive());
  }

  public static Map<String, Object> session(AttendanceSession s) {
    return fields(
        "id",
        s.getId(),
        "classroomId",
        id(s.getClassroom()),
        "subjectId",
        id(s.getSubject()),
        "sessionDate",
        s.getSessionDate(),
        "period",
        s.getPeriod());
  }

  public static Map<String, Object> attendance(Attendance a) {
    return fields(
        "id",
        a.getId(),
        "studentId",
        id(a.getStudent()),
        "studentName",
        a.getStudent().getFullName(),
        "rollId",
        a.getStudent().getRollId(),
        "classroomId",
        id(a.getClassroom()),
        "sessionId",
        id(a.getSession()),
        "subjectId",
        a.getSession() == null ? null : id(a.getSession().getSubject()),
        "attendanceDate",
        a.getAttendanceDate(),
        "status",
        a.getStatus(),
        "updatedAt",
        a.getUpdatedAt());
  }

  public static Map<String, Object> participation(ProgressNote n) {
    return fields(
        "id",
        n.getId(),
        "studentId",
        id(n.getStudent()),
        "studentName",
        n.getStudent().getFullName(),
        "classroomId",
        id(n.getClassroom()),
        "subjectId",
        id(n.getSubject()),
        "title",
        n.getTitle(),
        "category",
        n.getCategory(),
        "description",
        n.getContent(),
        "activityDate",
        n.getActivityDate(),
        "marksObtained",
        n.getMarksObtained(),
        "maximumMarks",
        n.getMaximumMarks(),
        "feedback",
        n.getFeedback(),
        "createdAt",
        n.getCreatedAt(),
        "updatedAt",
        n.getUpdatedAt());
  }

  public static Map<String, Object> feedback(TeacherFeedback f) {
    return fields(
        "id",
        f.getId(),
        "studentId",
        id(f.getStudent()),
        "studentName",
        f.getStudent().getFullName(),
        "subjectId",
        id(f.getSubject()),
        "category",
        f.getCategory(),
        "title",
        f.getTitle(),
        "description",
        f.getDescription(),
        "rating",
        f.getRating(),
        "feedbackDate",
        f.getFeedbackDate());
  }

  public static Map<String, Object> leave(LeaveRequest l) {
    return fields(
        "id",
        l.getId(),
        "studentId",
        id(l.getStudent()),
        "studentName",
        l.getStudent().getFullName(),
        "startDate",
        l.getStartDate(),
        "endDate",
        l.getEndDate(),
        "leaveType",
        l.getLeaveType(),
        "reason",
        l.getReason(),
        "status",
        l.getStatus(),
        "remarks",
        l.getRemarks(),
        "requestedDate",
        l.getCreatedAt(),
        "decisionDate",
        l.getDecisionDate());
  }

  public static Map<String, Object> preferences(TeacherPreferences p) {
    return fields(
        "minimumAttendance",
        p.getMinimumAttendance(),
        "attendanceWeight",
        p.getAttendanceWeight(),
        "participationWeight",
        p.getParticipationWeight(),
        "maximumScore",
        p.getMaximumScore(),
        "leavePolicy",
        p.getLeavePolicy(),
        "semesterStart",
        p.getSemesterStart(),
        "semesterEnd",
        p.getSemesterEnd());
  }
}
