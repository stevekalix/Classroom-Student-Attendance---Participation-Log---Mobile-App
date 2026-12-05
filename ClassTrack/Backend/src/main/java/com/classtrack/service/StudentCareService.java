package com.classtrack.service;

import static com.classtrack.service.AcademicAccess.*;

import com.classtrack.dto.request.AcademicRequests.*;
import com.classtrack.dto.response.PageResponse;
import com.classtrack.entity.*;
import com.classtrack.mapper.AcademicMapper;
import com.classtrack.repository.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class StudentCareService {
  private final AcademicAccess access;
  private final TeacherFeedbackRepository feedback;
  private final LeaveRequestRepository leaves;
  private static final Set<String> CATEGORIES =
      Set.of(
          "ACADEMIC_PERFORMANCE",
          "CLASSROOM_PARTICIPATION",
          "BEHAVIOUR",
          "DISCIPLINE",
          "ATTENDANCE",
          "COMMUNICATION",
          "IMPROVEMENT_SUGGESTIONS",
          "ACHIEVEMENT",
          "GENERAL_FEEDBACK");

  /** Feedback and leave lack classroom snapshots; scope these by the student's current roster. */
  private <T> Specification<T> rosterScope(AnalyticsService.Filter f) {
    access.scope(f.studentId(), f.classroomId(), f.subjectId());
    Long subjectClass =
        f.subjectId() == null ? null : access.subject(f.subjectId()).getClassroom().getId();
    return (r, q, c) -> {
      var p = new ArrayList<jakarta.persistence.criteria.Predicate>();
      if (f.classroomId() != null)
        p.add(c.equal(r.get("student").get("classroom").get("id"), f.classroomId()));
      if (subjectClass != null)
        p.add(c.equal(r.get("student").get("classroom").get("id"), subjectClass));
      if (f.department() != null)
        p.add(c.equal(r.get("student").get("department"), f.department()));
      if (f.semester() != null)
        p.add(c.equal(r.get("student").get("classroom").get("semester"), f.semester()));
      return c.and(p.toArray(jakarta.persistence.criteria.Predicate[]::new));
    };
  }

  public PageResponse<Map<String, Object>> reportFeedback(
      AnalyticsService.Filter f, int page, int size) {
    Specification<TeacherFeedback> base =
        access.filter(
            f.studentId(),
            null,
            f.subjectId(),
            f.startDate(),
            f.endDate(),
            "feedbackDate",
            null,
            null,
            null);
    var p = feedback.findAll(base.and(rosterScope(f)), page(page, size, "feedbackDate"));
    return new PageResponse<>(
        p.map(AcademicMapper::feedback).getContent(),
        page,
        p.getTotalPages(),
        p.getTotalElements());
  }

  public PageResponse<Map<String, Object>> reportLeaves(
      AnalyticsService.Filter f, String status, int page, int size) {
    range(f.startDate(), f.endDate());
    Long owner = access.teacherId();
    Specification<LeaveRequest> base =
        (r, q, c) -> {
          var p = new ArrayList<jakarta.persistence.criteria.Predicate>();
          p.add(c.equal(r.get("teacher").get("id"), owner));
          p.add(c.lessThanOrEqualTo(r.get("startDate"), f.endDate()));
          p.add(c.greaterThanOrEqualTo(r.get("endDate"), f.startDate()));
          if (f.studentId() != null) p.add(c.equal(r.get("student").get("id"), f.studentId()));
          if (status != null) p.add(c.equal(r.get("status"), status));
          return c.and(p.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    var p = leaves.findAll(base.and(rosterScope(f)), page(page, size, "startDate"));
    return new PageResponse<>(
        p.map(AcademicMapper::leave).getContent(), page, p.getTotalPages(), p.getTotalElements());
  }

  public PageResponse<Map<String, Object>> feedback(
      Long student, LocalDate start, LocalDate end, String category, int page, int size) {
    if (category != null) require(CATEGORIES.contains(category), "Invalid feedback category");
    var p =
        feedback.findAll(
            access.filter(student, null, null, start, end, "feedbackDate", category, null, null),
            page(page, size, "feedbackDate"));
    return new PageResponse<>(
        p.map(AcademicMapper::feedback).getContent(),
        page,
        p.getTotalPages(),
        p.getTotalElements());
  }

  public Map<String, Object> saveFeedback(Long id, FeedbackInput r) {
    require(CATEGORIES.contains(r.category()), "Invalid feedback category");
    TeacherFeedback f =
        id == null
            ? new TeacherFeedback()
            : feedback
                .findByIdAndTeacherId(id, access.teacherId())
                .orElseThrow(() -> missing("Feedback"));
    f.setStudent(access.student(r.studentId()));
    f.setTeacher(access.teacher());
    f.setSubject(r.subjectId() == null ? null : access.subject(r.subjectId()));
    f.setCategory(r.category());
    f.setTitle(r.title());
    f.setDescription(r.description());
    f.setRating(r.rating());
    f.setFeedbackDate(r.feedbackDate());
    return AcademicMapper.feedback(feedback.saveAndFlush(f));
  }

  public void deleteFeedback(Long id) {
    feedback.delete(
        feedback
            .findByIdAndTeacherId(id, access.teacherId())
            .orElseThrow(() -> missing("Feedback")));
  }

  public Map<String, Object> getFeedback(Long id) {
    return AcademicMapper.feedback(
        feedback
            .findByIdAndTeacherId(id, access.teacherId())
            .orElseThrow(() -> missing("Feedback")));
  }

  public LeaveRequest ownedLeave(Long id) {
    return leaves.findByIdAndTeacherId(id, access.teacherId()).orElseThrow(() -> missing("Leave"));
  }

  public Map<String, Object> leave(Long id) {
    return AcademicMapper.leave(ownedLeave(id));
  }

  public PageResponse<Map<String, Object>> leaves(
      Long student, LocalDate start, LocalDate end, String status, int page, int size) {
    if (student != null) access.student(student);
    if (start != null && end != null) range(start, end);
    require(
        status == null || Set.of("PENDING", "APPROVED", "REJECTED").contains(status),
        "Invalid leave status");
    Long owner = access.teacherId();
    Specification<LeaveRequest> spec =
        (r, q, c) -> {
          var p = new ArrayList<jakarta.persistence.criteria.Predicate>();
          p.add(c.equal(r.get("teacher").get("id"), owner));
          if (student != null) p.add(c.equal(r.get("student").get("id"), student));
          if (start != null) p.add(c.greaterThanOrEqualTo(r.get("endDate"), start));
          if (end != null) p.add(c.lessThanOrEqualTo(r.get("startDate"), end));
          if (status != null) p.add(c.equal(r.get("status"), status));
          return c.and(p.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    var p = leaves.findAll(spec, page(page, size, "startDate"));
    return new PageResponse<>(
        p.map(AcademicMapper::leave).getContent(), page, p.getTotalPages(), p.getTotalElements());
  }

  public Map<String, Object> saveLeave(Long id, LeaveInput r) {
    range(r.startDate(), r.endDate());
    require(
        Set.of("MEDICAL", "PERSONAL", "EMERGENCY", "ON_DUTY", "OTHER").contains(r.leaveType()),
        "Invalid leave type");
    Student s = access.lockStudent(r.studentId());
    require(!r.startDate().isBefore(s.getEnrollmentDate()), "Leave cannot precede joining date");
    LeaveRequest l = id == null ? new LeaveRequest() : ownedLeave(id);
    require(
        id == null || l.getStudent().getId().equals(s.getId()),
        "Student cannot change on an existing leave request");
    require(id == null || l.getStatus().equals("PENDING"), "Only pending leave can be edited");
    l.setStudent(s);
    l.setTeacher(access.teacher());
    l.setStartDate(r.startDate());
    l.setEndDate(r.endDate());
    l.setLeaveType(r.leaveType());
    l.setReason(r.reason());
    return AcademicMapper.leave(leaves.saveAndFlush(l));
  }

  public Map<String, Object> decide(Long id, boolean approve, DecisionInput r) {
    // Lock the student row so concurrent approvals for this student cannot overlap.
    LeaveRequest l = ownedLeave(id);
    access.lockStudent(l.getStudent().getId());
    if (approve)
      require(
          leaves
              .approvedOverlaps(l.getStudent().getId(), id, l.getStartDate(), l.getEndDate())
              .isEmpty(),
          "Approved leave periods cannot overlap");
    l.setStatus(approve ? "APPROVED" : "REJECTED");
    l.setRemarks(r.remarks());
    l.setDecisionDate(Instant.now());
    return AcademicMapper.leave(leaves.saveAndFlush(l));
  }
}
