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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class ParticipationService {
  private final AcademicAccess access;
  private final NoteRepository notes;
  private final ClassroomMembershipRepository memberships;

  public ProgressNote owned(Long id) {
    return notes
        .findByIdAndTeacherId(id, access.teacherId())
        .filter(n -> !n.isArchived())
        .orElseThrow(() -> missing("Participation"));
  }

  public Map<String, Object> get(Long id) {
    return AcademicMapper.participation(owned(id));
  }

  public PageResponse<Map<String, Object>> list(
      Long student,
      Long classroom,
      Long subject,
      LocalDate start,
      LocalDate end,
      String category,
      String search,
      int page,
      int size) {
    if (category != null) com.classtrack.enums.NoteCategory.valueOf(category);
    var p =
        notes.findAll(
            access.filter(
                student, classroom, subject, start, end, "activityDate", category, search, false),
            page(page, size, "activityDate"));
    return new PageResponse<>(
        p.map(AcademicMapper::participation).getContent(),
        page,
        p.getTotalPages(),
        p.getTotalElements());
  }

  public Map<String, Object> save(Long id, ParticipationInput r) {
    Student student = access.student(r.studentId());
    require(student.isActive() || id != null, "Student is archived");
    require(
        !r.activityDate().isBefore(student.getEnrollmentDate()),
        "Activity cannot precede joining date");
    require(
        (r.marksObtained() == null) == (r.maximumMarks() == null),
        "Provide both marks obtained and maximum marks, or leave both empty");
    require(
        r.marksObtained() == null || r.marksObtained().compareTo(r.maximumMarks()) <= 0,
        "Marks obtained exceed maximum marks");
    Classroom c =
        r.classroomId() == null ? student.getClassroom() : access.classroom(r.classroomId());
    Subject subject = r.subjectId() == null ? null : access.subject(r.subjectId());
    require(
        subject == null || (c != null && subject.getClassroom().getId().equals(c.getId())),
        "Subject must belong to selected classroom");
    ProgressNote n = id == null ? new ProgressNote() : owned(id);
    if (c != null
        && (id == null
            || n.getClassroom() == null
            || !n.getClassroom().getId().equals(c.getId())
            || !Objects.equals(n.getActivityDate(), r.activityDate()))) {
      require(
          memberships.count(
                  (m, q, cb) ->
                      cb.and(
                          cb.equal(m.get("student").get("id"), student.getId()),
                          cb.equal(m.get("classroom").get("id"), c.getId()),
                          cb.lessThanOrEqualTo(m.get("startDate"), r.activityDate()),
                          cb.or(
                              cb.isNull(m.get("endDate")),
                              cb.greaterThan(m.get("endDate"), r.activityDate()))))
              > 0,
          "Student was not enrolled in this classroom on the activity date");
    }
    require(
        id == null || n.getStudent().getId().equals(student.getId()),
        "Student cannot change on an existing participation");
    n.setTeacher(access.teacher());
    n.setStudent(student);
    n.setClassroom(c);
    n.setSubject(subject);
    n.setTitle(r.title().strip());
    n.setCategory(r.category());
    n.setContent(r.description());
    n.setActivityDate(r.activityDate());
    n.setMarksObtained(r.marksObtained());
    n.setMaximumMarks(r.maximumMarks());
    n.setFeedback(r.feedback());
    return AcademicMapper.participation(notes.saveAndFlush(n));
  }

  public void archive(Long id) {
    owned(id).setArchived(true);
  }
}
