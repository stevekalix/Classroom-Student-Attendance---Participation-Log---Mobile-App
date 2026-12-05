package com.classtrack.controller;

import com.classtrack.dto.request.ReportFilter;
import com.classtrack.service.ReportService;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/reports")
public class ReportController {
  private final ReportService service;

  @GetMapping("/{type}/{format}")
  public ResponseEntity<byte[]> report(
      @PathVariable String type, @PathVariable String format, @ModelAttribute ReportFilter filter)
      throws IOException {
    com.classtrack.service.AcademicAccess.require(
        format.equals("pdf") || format.equals("csv"), "Choose PDF or CSV");
    com.classtrack.service.AcademicAccess.require(
        !type.equals("student") || filter.getStudentId() != null, "Student is required");
    boolean pdf = format.equals("pdf");
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(pdf ? "application/pdf" : "text/csv;charset=UTF-8"))
        .cacheControl(CacheControl.noStore())
        .header("X-Content-Type-Options", "nosniff")
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename("ClassTrack-" + type + "." + format)
                .build()
                .toString())
        .body(pdf ? service.pdf(type, filter.value()) : service.csv(type, filter.value()));
  }

  @GetMapping("/student/{id}/pdf")
  public ResponseEntity<byte[]> student(@PathVariable Long id, @ModelAttribute ReportFilter f)
      throws IOException {
    f.setStudentId(id);
    return report("student", "pdf", f);
  }
}
