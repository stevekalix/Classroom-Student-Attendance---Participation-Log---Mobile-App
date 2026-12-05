package com.classtrack.service;

import static com.classtrack.service.AcademicAccess.require;

import com.classtrack.dto.request.AcademicRequests.*;
import com.classtrack.dto.response.PageResponse;
import com.classtrack.entity.*;
import com.classtrack.mapper.*;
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
public class ClassroomService {
  private final AcademicAccess access;
  private final ClassroomRepository classrooms;
  private final SubjectRepository subjects;
  private final StudentRepository students;
  private final ClassroomMembershipRepository memberships;

  public PageResponse<Map<String, Object>> list(boolean active, int page, int size) {
    Long owner = access.teacherId();
    var p =
        classrooms.findAll(
            (r, q, c) ->
                c.and(c.equal(r.get("teacher").get("id"), owner), c.equal(r.get("active"), active)),
            AcademicAccess.page(page, size, "name"));
    return new PageResponse<>(
        p.map(AcademicMapper::classroom).getContent(),
        page,
        p.getTotalPages(),
        p.getTotalElements());
  }

  public Map<String, Object> save(Long id, ClassroomInput input) {
    Classroom c = id == null ? new Classroom() : access.classroom(id);
    if (id == null) c.setTeacher(access.teacher());
    c.setName(input.name().strip());
    c.setDepartment(input.department());
    c.setSection(input.section());
    c.setAcademicYear(input.academicYear());
    c.setSemester(input.semester());
    c.setDescription(input.description());
    return AcademicMapper.classroom(classrooms.saveAndFlush(c));
  }

  public Map<String, Object> get(Long id) {
    return AcademicMapper.classroom(access.classroom(id));
  }

  public void archive(Long id) {
    access.classroom(id).setActive(false);
  }

  public Map<String, Object> restore(Long id) {
    var c = access.classroom(id);
    c.setActive(true);
    return AcademicMapper.classroom(c);
  }

  public PageResponse<Map<String, Object>> subjects(
      Long classroomId, boolean active, int page, int size) {
    if (classroomId != null) access.classroom(classroomId);
    Long owner = access.teacherId();
    Specification<Subject> spec =
        (r, q, c) ->
            classroomId == null
                ? c.and(
                    c.equal(r.get("teacher").get("id"), owner), c.equal(r.get("active"), active))
                : c.and(
                    c.equal(r.get("teacher").get("id"), owner),
                    c.equal(r.get("classroom").get("id"), classroomId),
                    c.equal(r.get("active"), active));
    var p = subjects.findAll(spec, AcademicAccess.page(page, size, "name"));
    return new PageResponse<>(
        p.map(AcademicMapper::subject).getContent(), page, p.getTotalPages(), p.getTotalElements());
  }

  public Map<String, Object> saveSubject(Long id, SubjectInput input) {
    Classroom c = access.classroom(input.classroomId());
    require(c.isActive(), "Classroom is archived");
    Subject s = id == null ? new Subject() : access.subject(id);
    if (id == null) s.setTeacher(access.teacher());
    require(
        id == null || s.getClassroom().getId().equals(c.getId()),
        "A subject cannot move between classrooms");
    s.setClassroom(c);
    s.setName(input.name().strip());
    s.setCode(input.code().strip());
    s.setDescription(input.description());
    return AcademicMapper.subject(subjects.saveAndFlush(s));
  }

  public Map<String, Object> subject(Long id) {
    return AcademicMapper.subject(access.subject(id));
  }

  public void archiveSubject(Long id) {
    access.subject(id).setActive(false);
  }

  public void transfer(Long classroomId, MembershipInput input) {
    Student s = access.lockStudent(input.studentId());
    Classroom c = classroomId == null ? null : access.classroom(classroomId);
    require(s.isActive(), "Restore the student before changing membership");
    require(c == null || c.isActive(), "Classroom is archived");
    require(
        !input.effectiveDate().isBefore(s.getEnrollmentDate()),
        "Membership cannot precede joining date");
    var existing = memberships.findByStudentIdAndEndDateIsNull(s.getId());
    for (var m : existing) {
      require(
          !input.effectiveDate().isBefore(m.getStartDate()),
          "Transfer cannot precede current membership");
      if (c != null && m.getClassroom().getId().equals(c.getId())) return;
      m.setEndDate(input.effectiveDate());
    }
    if (c != null) {
      ClassroomMembership m = new ClassroomMembership();
      m.setTeacher(access.teacher());
      m.setStudent(s);
      m.setClassroom(c);
      m.setStartDate(input.effectiveDate());
      memberships.save(m);
      s.setClassName(c.getName());
      s.setDepartment(c.getDepartment());
      s.setSection(c.getSection());
      s.setAcademicYear(c.getAcademicYear());
    }
    s.setClassroom(c);
  }

  public void remove(Long classroomId, Long studentId, LocalDate effectiveDate) {
    access.classroom(classroomId);
    var s = access.lockStudent(studentId);
    require(
        s.getClassroom() != null && s.getClassroom().getId().equals(classroomId),
        "Student is not in this classroom");
    require(
        !effectiveDate.isAfter(com.classtrack.util.DateUtils.today()),
        "Future transfers are not supported");
    transfer(null, new MembershipInput(studentId, effectiveDate));
  }

  public PageResponse<com.classtrack.dto.response.StudentResponse> roster(
      Long id, int page, int size) {
    access.classroom(id);
    var p =
        students.findAll(
            (r, q, c) ->
                c.and(c.equal(r.get("classroom").get("id"), id), c.isTrue(r.get("isActive"))),
            AcademicAccess.page(page, size, "fullName"));
    return new PageResponse<>(
        p.map(s -> StudentMapper.toResponse(s, "UNMARKED")).getContent(),
        page,
        p.getTotalPages(),
        p.getTotalElements());
  }
}
