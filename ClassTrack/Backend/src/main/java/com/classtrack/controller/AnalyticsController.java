package com.classtrack.controller;

import com.classtrack.dto.request.ReportFilter;
import com.classtrack.dto.response.ApiResponse;
import com.classtrack.service.AnalyticsService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AnalyticsController {
  private final AnalyticsService analytics;

  @GetMapping("/analytics/participation-ranking")
  public ApiResponse<?> participationRanking(@ModelAttribute ReportFilter f) {
    return ApiResponse.ok(analytics.participationRanking(f.value()));
  }

  @GetMapping("/attendance/summary")
  public ApiResponse<?> attendance(@ModelAttribute ReportFilter f) {
    return ApiResponse.ok(analytics.attendance(f.value()));
  }

  @GetMapping("/attendance/student/{id}/summary")
  public ApiResponse<?> studentAttendance(@PathVariable Long id, @ModelAttribute ReportFilter f) {
    return ApiResponse.ok(analytics.attendance(f.value().student(id)));
  }

  @GetMapping("/attendance/classroom/{id}/summary")
  public ApiResponse<?> classAttendance(@PathVariable Long id, @ModelAttribute ReportFilter f) {
    return ApiResponse.ok(analytics.attendance(f.value().classroom(id)));
  }

  @GetMapping("/participations/summary")
  public ApiResponse<?> participation(@ModelAttribute ReportFilter f) {
    return ApiResponse.ok(analytics.participation(f.value()));
  }

  @GetMapping("/participations/student/{id}/summary")
  public ApiResponse<?> studentParticipation(
      @PathVariable Long id, @ModelAttribute ReportFilter f) {
    return ApiResponse.ok(analytics.participation(f.value().student(id)));
  }

  @GetMapping("/students/{id}/summary")
  public ApiResponse<?> summary(@PathVariable Long id, @ModelAttribute ReportFilter f) {
    return ApiResponse.ok(analytics.studentSummary(id, f.value()));
  }

  @GetMapping({"/classrooms/{id}/summary", "/analytics/classroom/{id}/performance"})
  public ApiResponse<?> classroom(@PathVariable Long id, @ModelAttribute ReportFilter f) {
    return ApiResponse.ok(analytics.dashboard(f.value().classroom(id)));
  }

  @GetMapping("/analytics/student/{id}/performance")
  public ApiResponse<?> performance(@PathVariable Long id, @ModelAttribute ReportFilter f) {
    return ApiResponse.ok(analytics.performance(f.value().student(id)));
  }

  @GetMapping("/analytics/dashboard")
  public ApiResponse<?> dashboard(@ModelAttribute ReportFilter f) {
    return ApiResponse.ok(analytics.dashboard(f.value()));
  }

  @GetMapping("/analytics/rankings")
  public ApiResponse<?> rankings(@ModelAttribute ReportFilter f) {
    return ApiResponse.ok(analytics.rankings(f.value()));
  }

  @GetMapping("/analytics/low-attendance")
  public ApiResponse<?> low(@ModelAttribute ReportFilter f) {
    return ApiResponse.ok(
        analytics.rankings(f.value()).stream()
            .filter(
                r -> Boolean.TRUE.equals(((Map<?, ?>) r.get("attendance")).get("lowAttendance")))
            .toList());
  }
}
