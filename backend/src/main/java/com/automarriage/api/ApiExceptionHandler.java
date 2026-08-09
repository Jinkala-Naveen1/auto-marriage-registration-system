package com.automarriage.api;

import com.automarriage.draft.DraftSchemaCompatibilityException;
import com.automarriage.draft.DraftValidationException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiExceptionHandler {
  @ExceptionHandler(DraftValidationException.class)
  ResponseEntity<ApiError> validation(DraftValidationException exception) {
    var errors = exception.violations().stream()
        .map(v -> new ApiError.FieldError(v.code(), v.field(), v.message()))
        .toList();
    return ResponseEntity.badRequest().body(
        new ApiError("DRAFT_VALIDATION_FAILED", "Draft contains invalid values", errors));
  }

  @ExceptionHandler(DraftSchemaCompatibilityException.class)
  ResponseEntity<ApiError> compatibility(DraftSchemaCompatibilityException exception) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(new ApiError("UNSUPPORTED_DRAFT_SCHEMA", exception.getMessage()));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  ResponseEntity<ApiError> unreadable(HttpMessageNotReadableException exception) {
    return ResponseEntity.badRequest().body(new ApiError("INVALID_REQUEST", "Request body is invalid"));
  }

  @ExceptionHandler(ResponseStatusException.class)
  ResponseEntity<ApiError> status(ResponseStatusException exception) {
    String message = exception.getReason() == null ? "Request failed" : exception.getReason();
    return ResponseEntity.status(exception.getStatusCode())
        .body(new ApiError(exception.getStatusCode().toString(), message, List.of()));
  }
}
