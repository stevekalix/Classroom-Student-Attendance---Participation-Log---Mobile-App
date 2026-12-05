package com.classtrack.mapper;

import com.classtrack.dto.response.StudentResponse;
import com.classtrack.entity.Student;

public final class StudentMapper {
  private StudentMapper() {}

  public static StudentResponse toResponse(Student s, String status) {
    return new StudentResponse(
        s.getId(),
        s.getFullName(),
        s.getRollId(),
        s.getClassName(),
        s.getSubjectGroup(),
        s.getEnrollmentDate(),
        s.getAcademicNotes(),
        s.isActive(),
        status,
        s.getClassroom() == null ? null : s.getClassroom().getId(),
        s.getEmail(),
        s.getPhone(),
        s.getDepartment(),
        s.getSection(),
        s.getAcademicYear(),
        s.getCreatedAt(),
        s.getUpdatedAt());
  }
}
