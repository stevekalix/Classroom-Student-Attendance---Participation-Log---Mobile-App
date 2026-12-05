package com.classtrack.dto.request;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record StudentRequest(
    @NotBlank @Size(max = 150) String fullName,
    @NotBlank @Size(max = 50) String rollId,
    @NotBlank @Size(max = 100) String className,
    @NotBlank @Size(max = 100) String subjectGroup,
    @NotNull LocalDate enrollmentDate,
    @Size(max = 10000) String academicNotes,
    Long classroomId,
    @Email @Size(max = 254) String email,
    @Size(max = 30) String phone,
    @Size(max = 100) String department,
    @Size(max = 50) String section,
    @Size(max = 30) String academicYear) {
  public StudentRequest(
      String fullName,
      String rollId,
      String className,
      String subjectGroup,
      LocalDate enrollmentDate,
      String academicNotes) {
    this(
        fullName,
        rollId,
        className,
        subjectGroup,
        enrollmentDate,
        academicNotes,
        null,
        null,
        null,
        null,
        null,
        null);
  }
}
