package com.classtrack.controller;

import com.classtrack.dto.response.ApiResponse;
import com.classtrack.service.StudentLifecycleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/students")
public class StudentLifecycleController {
  private final StudentLifecycleService service;

  @PatchMapping("/{id}/restore")
  public ApiResponse<?> restore(@PathVariable Long id) {
    return ApiResponse.ok(service.restore(id));
  }
}
