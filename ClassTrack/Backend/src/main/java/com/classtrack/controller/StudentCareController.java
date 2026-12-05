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
public class StudentCareController {
  private final StudentCareService service;

  @GetMapping("/feedback/{id}")
  public ApiResponse<?> feedbackDetail(@PathVariable Long id) {
    return ApiResponse.ok(service.getFeedback(id));
  }

  @GetMapping("/feedback")
  public ApiResponse<?> feedback(
      @RequestParam(required = false) Long studentId,
      @RequestParam(required = false) LocalDate startDate,
      @RequestParam(required = false) LocalDate endDate,
      @RequestParam(required = false) String category,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.ok(service.feedback(studentId, startDate, endDate, category, page, size));
  }

  @GetMapping("/feedback/student/{id}")
  public ApiResponse<?> studentFeedback(
      @PathVariable Long id,
      @RequestParam(required = false) LocalDate startDate,
      @RequestParam(required = false) LocalDate endDate,
      @RequestParam(required = false) String category,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.ok(service.feedback(id, startDate, endDate, category, page, size));
  }

  @PostMapping("/feedback")
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<?> createFeedback(@Valid @RequestBody FeedbackInput r) {
    return ApiResponse.ok(service.saveFeedback(null, r));
  }

  @PutMapping("/feedback/{id}")
  public ApiResponse<?> updateFeedback(@PathVariable Long id, @Valid @RequestBody FeedbackInput r) {
    return ApiResponse.ok(service.saveFeedback(id, r));
  }

  @DeleteMapping("/feedback/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteFeedback(@PathVariable Long id) {
    service.deleteFeedback(id);
  }

  @GetMapping("/leaves")
  public ApiResponse<?> leaves(
      @RequestParam(required = false) Long studentId,
      @RequestParam(required = false) LocalDate startDate,
      @RequestParam(required = false) LocalDate endDate,
      @RequestParam(required = false) String status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.ok(service.leaves(studentId, startDate, endDate, status, page, size));
  }

  @GetMapping("/leaves/student/{id}")
  public ApiResponse<?> studentLeaves(
      @PathVariable Long id,
      @RequestParam(required = false) LocalDate startDate,
      @RequestParam(required = false) LocalDate endDate,
      @RequestParam(required = false) String status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.ok(service.leaves(id, startDate, endDate, status, page, size));
  }

  @GetMapping("/leaves/{id}")
  public ApiResponse<?> leave(@PathVariable Long id) {
    return ApiResponse.ok(service.leave(id));
  }

  @PostMapping("/leaves")
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<?> createLeave(@Valid @RequestBody LeaveInput r) {
    return ApiResponse.ok(service.saveLeave(null, r));
  }

  @PutMapping("/leaves/{id}")
  public ApiResponse<?> updateLeave(@PathVariable Long id, @Valid @RequestBody LeaveInput r) {
    return ApiResponse.ok(service.saveLeave(id, r));
  }

  @PatchMapping("/leaves/{id}/approve")
  public ApiResponse<?> approve(@PathVariable Long id, @Valid @RequestBody DecisionInput r) {
    return ApiResponse.ok(service.decide(id, true, r));
  }

  @PatchMapping("/leaves/{id}/reject")
  public ApiResponse<?> reject(@PathVariable Long id, @Valid @RequestBody DecisionInput r) {
    return ApiResponse.ok(service.decide(id, false, r));
  }
}
