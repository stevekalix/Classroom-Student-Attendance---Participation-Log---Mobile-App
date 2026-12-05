package com.classtrack.service;

import static com.classtrack.service.AcademicAccess.*;

import com.classtrack.dto.request.AcademicRequests.*;
import com.classtrack.dto.response.PageResponse;
import com.classtrack.entity.*;
import com.classtrack.mapper.AcademicMapper;
import com.classtrack.repository.*;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class SessionAttendanceService {
  private final AcademicAccess access;
  private final AttendanceSessionRepository sessions;
  private final AttendanceRepository marks;
  private final ClassroomMembershipRepository memberships;
  private final StudentRepository students;

  public Map<String, Object> create(SessionInput r) {
    var c = access.classroom(r.classroomId());
    var subject = access.subject(r.subjectId());
    require(c.isActive() && subject.isActive(), "Classroom or subject is archived");
    require(
        subject.getClassroom().getId().equals(c.getId()),
        "Subject belongs to a different classroom");
    var existing =
        sessions.findByClassroomIdAndSessionDateAndPeriod(
            c.getId(), r.sessionDate(), r.period().strip());
    if (existing.isPresent()) {
      require(
          existing.get().getSubject().getId().equals(subject.getId()),
          "This period is already assigned to a different subject");
      return AcademicMapper.session(existing.get());
    }
    var s = new AttendanceSession();
    s.setTeacher(access.teacher());
    s.setClassroom(c);
    s.setSubject(subject);
    s.setSessionDate(r.sessionDate());
    s.setPeriod(r.period().strip());
    return AcademicMapper.session(sessions.saveAndFlush(s));
  }

  public PageResponse<Map<String, Object>> list(
      Long classroom, Long subject, LocalDate start, LocalDate end, int page, int size) {
    var p =
        sessions.findAll(
            access.filter(null, classroom, subject, start, end, "sessionDate", null, null, null),
            page(page, size, "sessionDate"));
    return new PageResponse<>(
        p.map(AcademicMapper::session).getContent(), page, p.getTotalPages(), p.getTotalElements());
  }

  public boolean enrolled(Long student, AttendanceSession session) {
    return memberships.count(
            (r, q, c) ->
                c.and(
                    c.equal(r.get("student").get("id"), student),
                    c.equal(r.get("classroom").get("id"), session.getClassroom().getId()),
                    c.lessThanOrEqualTo(r.get("startDate"), session.getSessionDate()),
                    c.or(
                        c.isNull(r.get("endDate")),
                        c.greaterThan(r.get("endDate"), session.getSessionDate()))))
        > 0;
  }

  public PageResponse<com.classtrack.dto.response.StudentResponse> roster(
      Long sessionId, int page, int size) {
    var session = access.session(sessionId);
    Long owner = access.teacherId();
    Specification<Student> spec =
        (r, q, c) -> {
          var sub = q.subquery(Long.class);
          var m = sub.from(ClassroomMembership.class);
          sub.select(m.get("id"))
              .where(
                  c.equal(m.get("student").get("id"), r.get("id")),
                  c.equal(m.get("classroom").get("id"), session.getClassroom().getId()),
                  c.lessThanOrEqualTo(m.get("startDate"), session.getSessionDate()),
                  c.or(
                      c.isNull(m.get("endDate")),
                      c.greaterThan(m.get("endDate"), session.getSessionDate())));
          return c.and(c.equal(r.get("teacher").get("id"), owner), c.exists(sub));
        };
    var p = students.findAll(spec, page(page, size, "fullName"));
    return new PageResponse<>(
        p.map(
                s ->
                    com.classtrack.mapper.StudentMapper.toResponse(
                        s,
                        marks
                            .findByStudentIdAndSessionId(s.getId(), sessionId)
                            .map(a -> a.getStatus().name())
                            .orElse("UNMARKED")))
            .getContent(),
        page,
        p.getTotalPages(),
        p.getTotalElements());
  }

  public List<Map<String, Object>> bulk(SessionBulk r) {
    var session = access.session(r.sessionId());
    require(
        !session.getSessionDate().isAfter(com.classtrack.util.DateUtils.today()),
        "Future attendance cannot be marked");
    var ids = new HashSet<Long>();
    var result = new ArrayList<Map<String, Object>>();
    for (var entry : r.records()) {
      require(ids.add(entry.studentId()), "Duplicate student in batch");
      var student = access.lockStudent(entry.studentId());
      require(enrolled(student.getId(), session), "Student was not enrolled for this session");
      var a =
          marks
              .findByStudentIdAndSessionId(student.getId(), session.getId())
              .orElseGet(Attendance::new);
      a.setStudent(student);
      a.setSession(session);
      a.setClassroom(session.getClassroom());
      a.setAttendanceDate(session.getSessionDate());
      a.setStatus(entry.status());
      result.add(AcademicMapper.attendance(marks.saveAndFlush(a)));
    }
    return result;
  }

  public PageResponse<Map<String, Object>> history(
      Long student,
      Long classroom,
      Long subject,
      Long session,
      LocalDate start,
      LocalDate end,
      String status,
      int page,
      int size) {
    access.scope(student, classroom, subject);
    if (session != null) access.session(session);
    if (start != null && end != null) range(start, end);
    if (status != null) com.classtrack.enums.AttendanceStatus.valueOf(status);
    Long owner = access.teacherId();
    Specification<Attendance> spec =
        (r, q, c) -> {
          var p = new ArrayList<jakarta.persistence.criteria.Predicate>();
          p.add(c.equal(r.get("student").get("teacher").get("id"), owner));
          if (student != null) p.add(c.equal(r.get("student").get("id"), student));
          if (classroom != null) p.add(c.equal(r.get("classroom").get("id"), classroom));
          if (subject != null) p.add(c.equal(r.get("session").get("subject").get("id"), subject));
          if (session != null) p.add(c.equal(r.get("session").get("id"), session));
          if (start != null) p.add(c.greaterThanOrEqualTo(r.get("attendanceDate"), start));
          if (end != null) p.add(c.lessThanOrEqualTo(r.get("attendanceDate"), end));
          if (status != null)
            p.add(c.equal(r.get("status"), com.classtrack.enums.AttendanceStatus.valueOf(status)));
          return c.and(p.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    var p = marks.findAll(spec, page(page, size, "attendanceDate"));
    return new PageResponse<>(
        p.map(AcademicMapper::attendance).getContent(),
        page,
        p.getTotalPages(),
        p.getTotalElements());
  }
}
