package com.classtrack.dto.request;

import com.classtrack.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class AcademicRequests {
  private AcademicRequests() {}

  public record ClassroomInput(
      @NotBlank @Size(max = 100) String name,
      @Size(max = 100) String department,
      @Size(max = 50) String section,
      @Size(max = 30) String academicYear,
      @Size(max = 30) String semester,
      @Size(max = 10000) String description) {}

  public record SubjectInput(
      @NotNull Long classroomId,
      @NotBlank @Size(max = 150) String name,
      @NotBlank @Size(max = 50) String code,
      @Size(max = 10000) String description) {}

  public record MembershipInput(
      @NotNull Long studentId, @NotNull @PastOrPresent LocalDate effectiveDate) {}

  public record SessionInput(
      @NotNull Long classroomId,
      @NotNull Long subjectId,
      @NotNull LocalDate sessionDate,
      @NotBlank @Size(max = 50) String period) {}

  public record SessionMark(@NotNull Long studentId, @NotNull AttendanceStatus status) {}

  public record SessionBulk(
      @NotNull Long sessionId, @NotEmpty @Size(max = 500) List<@Valid SessionMark> records) {}

  public record ParticipationInput(
      @NotNull Long studentId,
      Long classroomId,
      Long subjectId,
      @NotBlank @Size(max = 200) String title,
      @NotNull NoteCategory category,
      @NotBlank @Size(max = 10000) String description,
      @NotNull @PastOrPresent LocalDate activityDate,
      @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal marksObtained,
      @DecimalMin(value = "0", inclusive = false) @Digits(integer = 10, fraction = 2)
          BigDecimal maximumMarks,
      @Size(max = 10000) String feedback) {}

  public record FeedbackInput(
      @NotNull Long studentId,
      Long subjectId,
      @NotBlank String category,
      @NotBlank @Size(max = 200) String title,
      @NotBlank @Size(max = 10000) String description,
      @Min(1) @Max(5) Integer rating,
      @NotNull @PastOrPresent LocalDate feedbackDate) {}

  public record LeaveInput(
      @NotNull Long studentId,
      @NotNull LocalDate startDate,
      @NotNull LocalDate endDate,
      @NotBlank String leaveType,
      @NotBlank @Size(max = 10000) String reason) {}

  public record DecisionInput(@Size(max = 10000) String remarks) {}

  public record PreferencesInput(
      @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal minimumAttendance,
      @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal attendanceWeight,
      @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal participationWeight,
      @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("99999999")
          BigDecimal maximumScore,
      @NotBlank String leavePolicy,
      LocalDate semesterStart,
      LocalDate semesterEnd) {}

  public record ProfileInput(
      @NotBlank @Size(max = 150) String fullName, @NotBlank @Email @Size(max = 254) String email) {}

  public record PasswordInput(
      @NotBlank String currentPassword, @StrongPassword String newPassword) {
    @Override
    public String toString() {
      return "PasswordInput[REDACTED]";
    }
  }
}
