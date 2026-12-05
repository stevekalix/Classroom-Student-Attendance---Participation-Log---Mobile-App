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
@RequestMapping("/api/v1/participations")
@RequiredArgsConstructor
public class ParticipationController {
  private final ParticipationService service;

  @GetMapping
  public ApiResponse<?> list(
      @RequestParam(required = false) Long studentId,
      @RequestParam(required = false) Long classroomId,
      @RequestParam(required = false) Long subjectId,
      @RequestParam(required = false) LocalDate startDate,
      @RequestParam(required = false) LocalDate endDate,
      @RequestParam(required = false) String category,
      @RequestParam(required = false) String search,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.ok(
        service.list(
            studentId, classroomId, subjectId, startDate, endDate, category, search, page, size));
  }

  @GetMapping("/student/{id}")
  public ApiResponse<?> student(
      @PathVariable Long id,
      @RequestParam(required = false) LocalDate startDate,
      @RequestParam(required = false) LocalDate endDate,
      @RequestParam(required = false) String category,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.ok(
        service.list(id, null, null, startDate, endDate, category, null, page, size));
  }

  @GetMapping("/{id}")
  public ApiResponse<?> get(@PathVariable Long id) {
    return ApiResponse.ok(service.get(id));
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<?> create(@Valid @RequestBody ParticipationInput r) {
    return ApiResponse.ok(service.save(null, r));
  }

  @PutMapping("/{id}")
  public ApiResponse<?> update(@PathVariable Long id, @Valid @RequestBody ParticipationInput r) {
    return ApiResponse.ok(service.save(id, r));
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable Long id) {
    service.archive(id);
  }
}
