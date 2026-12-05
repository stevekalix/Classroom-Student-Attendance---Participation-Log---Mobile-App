package com.classtrack.controller;

import com.classtrack.dto.request.AcademicRequests.*;
import com.classtrack.dto.response.ApiResponse;
import com.classtrack.service.*;
import jakarta.validation.Valid;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AcademicController {
  private final ClassroomService classrooms;
  private final SessionAttendanceService sessions;
  private final PreferencesService preferences;

  @GetMapping("/classrooms")
  public ApiResponse<?> classrooms(
      @RequestParam(defaultValue = "true") boolean active,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.ok(classrooms.list(active, page, size));
  }

  @GetMapping("/classrooms/{id}")
  public ApiResponse<?> classroom(@PathVariable Long id) {
    return ApiResponse.ok(classrooms.get(id));
  }

  @PostMapping("/classrooms")
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<?> createClass(@Valid @RequestBody ClassroomInput r) {
    return ApiResponse.ok(classrooms.save(null, r));
  }

  @PutMapping("/classrooms/{id}")
  public ApiResponse<?> updateClass(@PathVariable Long id, @Valid @RequestBody ClassroomInput r) {
    return ApiResponse.ok(classrooms.save(id, r));
  }

  @DeleteMapping("/classrooms/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void archiveClass(@PathVariable Long id) {
    classrooms.archive(id);
  }

  @PatchMapping("/classrooms/{id}/restore")
  public ApiResponse<?> restoreClass(@PathVariable Long id) {
    return ApiResponse.ok(classrooms.restore(id));
  }

  @GetMapping("/classrooms/{id}/students")
  public ApiResponse<?> roster(
      @PathVariable Long id,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.ok(classrooms.roster(id, page, size));
  }

  @PostMapping("/classrooms/{id}/students")
  public ApiResponse<?> transfer(@PathVariable Long id, @Valid @RequestBody MembershipInput r) {
    classrooms.transfer(id, r);
    return ApiResponse.ok(null);
  }

  @DeleteMapping("/classrooms/{id}/students/{studentId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void remove(
      @PathVariable Long id, @PathVariable Long studentId, @RequestParam LocalDate effectiveDate) {
    classrooms.remove(id, studentId, effectiveDate);
  }

  @GetMapping("/subjects")
  public ApiResponse<?> subjects(
      @RequestParam(required = false) Long classroomId,
      @RequestParam(defaultValue = "true") boolean active,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.ok(classrooms.subjects(classroomId, active, page, size));
  }

  @GetMapping("/subjects/{id}")
  public ApiResponse<?> subject(@PathVariable Long id) {
    return ApiResponse.ok(classrooms.subject(id));
  }

  @PostMapping("/subjects")
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<?> createSubject(@Valid @RequestBody SubjectInput r) {
    return ApiResponse.ok(classrooms.saveSubject(null, r));
  }

  @PutMapping("/subjects/{id}")
  public ApiResponse<?> updateSubject(@PathVariable Long id, @Valid @RequestBody SubjectInput r) {
    return ApiResponse.ok(classrooms.saveSubject(id, r));
  }

  @DeleteMapping("/subjects/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void archiveSubject(@PathVariable Long id) {
    classrooms.archiveSubject(id);
  }

  @PostMapping("/attendance/sessions")
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<?> createSession(@Valid @RequestBody SessionInput r) {
    return ApiResponse.ok(sessions.create(r));
  }

  @GetMapping("/attendance/sessions")
  public ApiResponse<?> sessions(
      @RequestParam(required = false) Long classroomId,
      @RequestParam(required = false) Long subjectId,
      @RequestParam(required = false) LocalDate startDate,
      @RequestParam(required = false) LocalDate endDate,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.ok(sessions.list(classroomId, subjectId, startDate, endDate, page, size));
  }

  @GetMapping("/attendance/sessions/{id}/students")
  public ApiResponse<?> sessionRoster(
      @PathVariable Long id,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "100") int size) {
    return ApiResponse.ok(sessions.roster(id, page, size));
  }

  @GetMapping(value = "/attendance", params = "!date")
  public ApiResponse<?> history(
      @RequestParam(required = false) Long studentId,
      @RequestParam(required = false) Long classroomId,
      @RequestParam(required = false) Long subjectId,
      @RequestParam(required = false) Long sessionId,
      @RequestParam(required = false) LocalDate startDate,
      @RequestParam(required = false) LocalDate endDate,
      @RequestParam(required = false) String status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.ok(
        sessions.history(
            studentId, classroomId, subjectId, sessionId, startDate, endDate, status, page, size));
  }

  @GetMapping("/preferences")
  public ApiResponse<?> preferences() {
    return ApiResponse.ok(preferences.get());
  }

  @PutMapping("/preferences")
  public ApiResponse<?> preferences(@Valid @RequestBody PreferencesInput r) {
    return ApiResponse.ok(preferences.save(r));
  }

  @PutMapping("/auth/profile")
  public ApiResponse<?> profile(@Valid @RequestBody ProfileInput r) {
    return ApiResponse.ok(preferences.profile(r));
  }

  @PostMapping("/auth/change-password")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void password(@Valid @RequestBody PasswordInput r) {
    preferences.password(r);
  }

  @PostMapping("/auth/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout() {
    preferences.logout();
  }
}
