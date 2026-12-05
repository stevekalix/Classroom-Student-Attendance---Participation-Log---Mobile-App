package com.classtrack.controller;

import com.classtrack.dto.request.*;
import com.classtrack.dto.response.*;
import com.classtrack.service.AttendanceService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AttendanceController {
  private final AttendanceService attendance;
  private final com.classtrack.service.SessionAttendanceService sessions;
  private final tools.jackson.databind.ObjectMapper json;
  private final jakarta.validation.Validator validator;

  @GetMapping(value = "/attendance", params = "date")
  public ApiResponse<List<AttendanceResponse>> daily(@RequestParam LocalDate date) {
    return ApiResponse.ok(attendance.daily(date));
  }

  @PostMapping("/attendance")
  public ApiResponse<AttendanceResponse> save(@Valid @RequestBody AttendanceRequest r) {
    return ApiResponse.ok(attendance.save(r));
  }

  @PostMapping("/attendance/bulk")
  public ApiResponse<?> bulk(@RequestBody java.util.Map<String, Object> body) {
    if (body.containsKey("sessionId")) {
      var r =
          json.convertValue(body, com.classtrack.dto.request.AcademicRequests.SessionBulk.class);
      if (!validator.validate(r).isEmpty())
        throw new IllegalArgumentException("Invalid session marks");
      return ApiResponse.ok(sessions.bulk(r));
    }
    var r = json.convertValue(body, BulkAttendanceRequest.class);
    if (!validator.validate(r).isEmpty()) throw new IllegalArgumentException("Invalid daily marks");
    return ApiResponse.ok(attendance.bulk(r));
  }

  @RequestMapping(
      value = "/attendance/{id}",
      method = {RequestMethod.PATCH, RequestMethod.PUT})
  public ApiResponse<AttendanceResponse> update(
      @PathVariable Long id, @Valid @RequestBody AttendanceRequest r) {
    return ApiResponse.ok(attendance.update(id, r));
  }

  @GetMapping("/students/{id}/attendance")
  public ApiResponse<List<AttendanceResponse>> history(@PathVariable Long id) {
    return ApiResponse.ok(attendance.history(id));
  }

  @GetMapping("/students/{id}/attendance/summary")
  public ApiResponse<AttendanceSummary> summary(@PathVariable Long id) {
    return ApiResponse.ok(attendance.summary(id));
  }
}
