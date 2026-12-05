package com.classtrack.exception;

import com.classtrack.dto.response.ApiResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {
  @ExceptionHandler(ApiException.class)
  ResponseEntity<?> api(ApiException e) {
    return ResponseEntity.status(e.getStatus())
        .body(ApiResponse.error(e.getMessage(), e.getCode()));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<?> validation(MethodArgumentNotValidException e) {
    return ResponseEntity.badRequest()
        .body(
            ApiResponse.error(
                e.getBindingResult().getFieldErrors().stream()
                    .map(f -> f.getField() + ": " + f.getDefaultMessage())
                    .sorted()
                    .findFirst()
                    .orElse("Invalid request"),
                "VALIDATION_ERROR"));
  }

  @ExceptionHandler({
    IllegalArgumentException.class,
    HttpMessageNotReadableException.class,
    MethodArgumentTypeMismatchException.class,
    org.springframework.web.bind.MissingServletRequestParameterException.class,
    org.springframework.web.multipart.support.MissingServletRequestPartException.class,
    org.springframework.validation.BindException.class
  })
  ResponseEntity<?> bad(Exception e) {
    return ResponseEntity.badRequest()
        .body(ApiResponse.error("Invalid request parameters or body", "BAD_REQUEST"));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ResponseEntity<?> conflict(Exception e) {
    return ResponseEntity.status(409)
        .body(ApiResponse.error("A record with these unique values already exists", "CONFLICT"));
  }

  @ExceptionHandler(AccessDeniedException.class)
  ResponseEntity<?> forbidden(Exception e) {
    return ResponseEntity.status(403).body(ApiResponse.error("Access denied", "FORBIDDEN"));
  }

  @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
  ResponseEntity<?> large(Exception e) {
    return ResponseEntity.status(413)
        .body(ApiResponse.error("Upload exceeds configured size limit", "UPLOAD_TOO_LARGE"));
  }

  @ExceptionHandler(java.io.IOException.class)
  ResponseEntity<?> storage(Exception e) {
    return ResponseEntity.status(503)
        .body(ApiResponse.error("File operation failed. Please retry.", "STORAGE_UNAVAILABLE"));
  }

  @ExceptionHandler(software.amazon.awssdk.core.exception.SdkException.class)
  ResponseEntity<?> cloudStorage(Exception e) {
    return ResponseEntity.status(503)
        .body(
            ApiResponse.error(
                "Cloud storage is temporarily unavailable. Please retry.", "STORAGE_UNAVAILABLE"));
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<?> unexpected(Exception e) {
    return ResponseEntity.internalServerError()
        .body(ApiResponse.error("An unexpected error occurred", "INTERNAL_ERROR"));
  }
}
