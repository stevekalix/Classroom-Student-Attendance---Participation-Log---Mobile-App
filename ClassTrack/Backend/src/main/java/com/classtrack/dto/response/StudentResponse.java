package com.classtrack.dto.response;

import java.time.*;

public record StudentResponse(
    Long id,
    String fullName,
    String rollId,
    String className,
    String subjectGroup,
    LocalDate enrollmentDate,
    String academicNotes,
    boolean isActive,
    String attendanceStatus,
    Long classroomId,
    String email,
    String phone,
    String department,
    String section,
    String academicYear,
    Instant createdAt,
    Instant updatedAt) {
  public StudentResponse(
      Long id,
      String fullName,
      String rollId,
      String className,
      String subjectGroup,
      LocalDate enrollmentDate,
      String academicNotes,
      boolean isActive,
      String attendanceStatus) {
    this(
        id,
        fullName,
        rollId,
        className,
        subjectGroup,
        enrollmentDate,
        academicNotes,
        isActive,
        attendanceStatus,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }
}
