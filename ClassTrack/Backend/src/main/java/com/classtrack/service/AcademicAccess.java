package com.classtrack.service;

import com.classtrack.entity.*;
import com.classtrack.exception.*;
import com.classtrack.repository.*;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AcademicAccess {
  private final AuthService auth;
  private final StudentRepository students;
  private final ClassroomRepository classrooms;
  private final SubjectRepository subjects;
  private final AttendanceSessionRepository sessions;

  public Long teacherId() {
    return auth.current().getId();
  }

  public Teacher teacher() {
    return auth.current();
  }

  public Student student(Long id) {
    return students.findByIdAndTeacherId(id, teacherId()).orElseThrow(() -> missing("Student"));
  }

  public Student lockStudent(Long id) {
    return students.lockOwned(id, teacherId()).orElseThrow(() -> missing("Student"));
  }

  public Classroom classroom(Long id) {
    return classrooms.findByIdAndTeacherId(id, teacherId()).orElseThrow(() -> missing("Classroom"));
  }

  public Subject subject(Long id) {
    return subjects.findByIdAndTeacherId(id, teacherId()).orElseThrow(() -> missing("Subject"));
  }

  public AttendanceSession session(Long id) {
    return sessions.findByIdAndTeacherId(id, teacherId()).orElseThrow(() -> missing("Session"));
  }

  public void scope(Long student, Long classroom, Long subject) {
    if (student != null) student(student);
    if (classroom != null) classroom(classroom);
    if (subject != null) subject(subject);
  }

  public static ResourceNotFoundException missing(String type) {
    return new ResourceNotFoundException(type + " not found");
  }

  public static void require(boolean condition, String message) {
    if (!condition) throw new ApiException(422, "VALIDATION_ERROR", message);
  }

  public static Pageable page(int page, int size, String sort) {
    require(page >= 0 && size > 0 && size <= 100, "Page size must be 1 to 100");
    return PageRequest.of(page, size, Sort.by(sort).descending().and(Sort.by("id")));
  }

  public static void range(LocalDate start, LocalDate end) {
    require(
        start != null && end != null && !start.isAfter(end),
        "Start date must be on or before end date");
  }

  public <T> Specification<T> filter(
      Long student,
      Long classroom,
      Long subject,
      LocalDate start,
      LocalDate end,
      String dateField,
      String category,
      String search,
      Boolean archived) {
    scope(student, classroom, subject);
    Long owner = teacherId();
    if (start != null && end != null) range(start, end);
    return (r, q, cb) -> {
      List<Predicate> p = new ArrayList<>();
      p.add(cb.equal(r.get("teacher").get("id"), owner));
      if (student != null) p.add(cb.equal(r.get("student").get("id"), student));
      if (classroom != null) p.add(cb.equal(r.get("classroom").get("id"), classroom));
      if (subject != null) p.add(cb.equal(r.get("subject").get("id"), subject));
      if (start != null) p.add(cb.greaterThanOrEqualTo(r.get(dateField), start));
      if (end != null) p.add(cb.lessThanOrEqualTo(r.get(dateField), end));
      if (category != null) p.add(cb.equal(r.get("category"), category));
      if (search != null && !search.isBlank())
        p.add(
            cb.like(
                cb.lower(r.get("title")),
                "%"
                    + search
                        .toLowerCase(Locale.ROOT)
                        .replace("!", "!!")
                        .replace("%", "!%")
                        .replace("_", "!_")
                    + "%",
                '!'));
      if (archived != null) p.add(cb.equal(r.get("archived"), archived));
      return cb.and(p.toArray(Predicate[]::new));
    };
  }
}
