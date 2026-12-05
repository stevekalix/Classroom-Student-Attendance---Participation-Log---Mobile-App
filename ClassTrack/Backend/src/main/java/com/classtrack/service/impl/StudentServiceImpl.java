package com.classtrack.service.impl;

import com.classtrack.dto.request.*;
import com.classtrack.dto.response.*;
import com.classtrack.entity.*;
import com.classtrack.exception.*;
import com.classtrack.mapper.StudentMapper;
import com.classtrack.repository.*;
import com.classtrack.service.*;
import com.classtrack.util.DateUtils;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class StudentServiceImpl implements StudentService {
  private final StudentRepository students;
  private final AttendanceRepository attendance;
  private final AuthService auth;
  private final ClassroomService classroomService;
  private final ClassroomMembershipRepository memberships;

  public Student owned(Long id) {
    return students
        .findByIdAndTeacherId(id, auth.current().getId())
        .orElseThrow(() -> new ResourceNotFoundException("Student not found"));
  }

  private StudentResponse response(Student s, LocalDate date) {
    return StudentMapper.toResponse(
        s,
        attendance
            .findByStudentIdAndAttendanceDate(s.getId(), date)
            .map(a -> a.getStatus().name())
            .orElse("UNMARKED"));
  }

  public StudentResponse get(Long id) {
    return response(owned(id), DateUtils.today());
  }

  public PageResponse<StudentResponse> list(
      String search,
      String className,
      String subjectGroup,
      String status,
      Boolean active,
      LocalDate date,
      int page,
      int size,
      String sort,
      Long classroomId,
      String department,
      String section) {
    if (page < 0 || size < 1 || size > 100) throw new IllegalArgumentException("Invalid page");
    if (status != null && !Set.of("PRESENT", "ABSENT", "LATE", "UNMARKED").contains(status))
      throw new IllegalArgumentException("Invalid status");
    if (!Set.of("fullName", "rollId", "enrollmentDate", "createdAt", "attendancePercentage")
        .contains(sort)) throw new IllegalArgumentException("Invalid sort");
    if (classroomId != null) classroomService.get(classroomId);
    Long teacherId = auth.current().getId();
    Specification<Student> spec =
        (root, q, cb) -> {
          List<Predicate> p = new ArrayList<>();
          p.add(cb.equal(root.get("teacher").get("id"), teacherId));
          if (classroomId != null) p.add(cb.equal(root.get("classroom").get("id"), classroomId));
          if (department != null && !department.isBlank())
            p.add(cb.equal(root.get("department"), department));
          if (section != null && !section.isBlank()) p.add(cb.equal(root.get("section"), section));
          if (active != null) p.add(cb.equal(root.get("isActive"), active));
          if (search != null && !search.isBlank()) {
            String term =
                "%"
                    + search
                        .toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\")
                        .replace("%", "\\%")
                        .replace("_", "\\_")
                    + "%";
            p.add(
                cb.or(
                    cb.like(cb.lower(root.get("fullName")), term, '\\'),
                    cb.like(cb.lower(root.get("rollId")), term, '\\')));
          }
          if (className != null && !className.isBlank())
            p.add(cb.equal(cb.lower(root.get("className")), className.toLowerCase(Locale.ROOT)));
          if (subjectGroup != null && !subjectGroup.isBlank())
            p.add(
                cb.equal(
                    cb.lower(root.get("subjectGroup")), subjectGroup.toLowerCase(Locale.ROOT)));
          if (status != null) {
            var sub = q.subquery(Long.class);
            var a = sub.from(Attendance.class);
            var match =
                cb.and(
                    cb.equal(a.get("student").get("id"), root.get("id")),
                    cb.equal(a.get("attendanceDate"), date));
            if (!status.equals("UNMARKED"))
              match =
                  cb.and(
                      match,
                      cb.equal(
                          a.get("status"), com.classtrack.enums.AttendanceStatus.valueOf(status)));
            sub.select(a.get("id")).where(match);
            p.add(status.equals("UNMARKED") ? cb.not(cb.exists(sub)) : cb.exists(sub));
          }
          return cb.and(p.toArray(Predicate[]::new));
        };
    var result =
        students.findAll(
            spec, PageRequest.of(page, size, Sort.by(sort).ascending().and(Sort.by("id"))));
    return new PageResponse<>(
        result.getContent().stream().map(s -> response(s, date)).toList(),
        page,
        result.getTotalPages(),
        result.getTotalElements());
  }

  public StudentResponse create(StudentRequest r) {
    Student s = new Student();
    s.setTeacher(auth.current());
    apply(s, r);
    students.saveAndFlush(s);
    if (r.classroomId() != null)
      classroomService.transfer(
          r.classroomId(),
          new com.classtrack.dto.request.AcademicRequests.MembershipInput(
              s.getId(), r.enrollmentDate()));
    return response(s, DateUtils.today());
  }

  public StudentResponse update(Long id, StudentRequest r) {
    Student s =
        students
            .lockOwned(id, auth.current().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Student not found"));
    if (memberships.count((root, q, cb) -> cb.equal(root.get("student").get("id"), id)) > 0
        && !s.getEnrollmentDate().equals(r.enrollmentDate()))
      throw new ApiException(
          422, "JOINING_DATE_LOCKED", "Joining date cannot change after membership is recorded");
    apply(s, r);
    if (r.classroomId() != null
        && (s.getClassroom() == null || !r.classroomId().equals(s.getClassroom().getId())))
      classroomService.transfer(
          r.classroomId(),
          new com.classtrack.dto.request.AcademicRequests.MembershipInput(id, DateUtils.today()));
    students.saveAndFlush(s);
    return response(s, DateUtils.today());
  }

  private void apply(Student s, StudentRequest r) {
    if (students.existsByTeacherIdAndRollIdAndIdNot(
        s.getTeacher().getId(), r.rollId().strip(), s.getId() == null ? 0L : s.getId()))
      throw new DuplicateResourceException("Roll ID already exists");
    s.setFullName(r.fullName().strip());
    s.setRollId(r.rollId().strip());
    s.setClassName(r.className().strip());
    s.setSubjectGroup(r.subjectGroup().strip());
    s.setEnrollmentDate(r.enrollmentDate());
    s.setAcademicNotes(r.academicNotes());
    if (r.email() != null) s.setEmail(r.email());
    if (r.phone() != null) s.setPhone(r.phone());
    if (r.department() != null) s.setDepartment(r.department());
    if (r.section() != null) s.setSection(r.section());
    if (r.academicYear() != null) s.setAcademicYear(r.academicYear());
  }

  public void delete(Long id) {
    Student s =
        students
            .lockOwned(id, auth.current().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Student not found"));
    s.setActive(false);
    for (var m : memberships.findByStudentIdAndEndDateIsNull(id))
      m.setEndDate(
          DateUtils.today().isBefore(m.getStartDate()) ? m.getStartDate() : DateUtils.today());
    students.save(s);
  }
}
