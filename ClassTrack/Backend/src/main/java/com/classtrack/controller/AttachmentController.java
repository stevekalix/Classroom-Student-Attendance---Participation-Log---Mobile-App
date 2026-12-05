package com.classtrack.controller;

import com.classtrack.dto.response.ApiResponse;
import com.classtrack.service.AttachmentService;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AttachmentController {
  private final AttachmentService service;

  @PostMapping(
      value = "/participations/{id}/attachments",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<?> upload(
      @PathVariable Long id, @RequestPart("files") List<MultipartFile> files) throws IOException {
    return ApiResponse.ok(service.upload(id, false, files));
  }

  @GetMapping("/participations/{id}/attachments")
  public ApiResponse<?> list(@PathVariable Long id) {
    return ApiResponse.ok(service.list(id, false));
  }

  @GetMapping("/attachments/{id}/download")
  public ResponseEntity<byte[]> download(@PathVariable Long id) throws IOException {
    return service.download(id, false);
  }

  @DeleteMapping("/attachments/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable Long id) {
    service.delete(id, false);
  }

  @PostMapping(value = "/leaves/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<?> leaveUpload(
      @PathVariable Long id, @RequestPart("files") List<MultipartFile> files) throws IOException {
    return ApiResponse.ok(service.upload(id, true, files));
  }

  @GetMapping("/leaves/{id}/attachments")
  public ApiResponse<?> leaveList(@PathVariable Long id) {
    return ApiResponse.ok(service.list(id, true));
  }

  @GetMapping("/leave-attachments/{id}/download")
  public ResponseEntity<byte[]> leaveDownload(@PathVariable Long id) throws IOException {
    return service.download(id, true);
  }

  @DeleteMapping("/leave-attachments/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void leaveDelete(@PathVariable Long id) {
    service.delete(id, true);
  }

  @PostMapping(value = "/students/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void photo(@PathVariable Long id, @RequestPart("file") MultipartFile file)
      throws IOException {
    service.photo(id, file);
  }

  @GetMapping("/students/{id}/photo")
  public ResponseEntity<byte[]> photo(@PathVariable Long id) throws IOException {
    return service.photo(id);
  }
}
