package com.automarriage.api;

import com.automarriage.auth.AuthenticationException;
import com.automarriage.draft.DraftSchemaCompatibilityException;
import com.automarriage.draft.DraftValidationException;
import com.automarriage.evidence.EvidenceException;
import com.automarriage.evidence.EvidenceType;
import com.automarriage.lifecycle.InvalidLifecycleTransitionException;
import com.automarriage.persistence.StaleApplicationVersionException;
import com.automarriage.submission.IdempotencyKeyReusedException;
import com.automarriage.submission.InvalidIdempotencyKeyException;
import com.automarriage.submission.SubmissionNotReadyException;
import com.automarriage.snapshot.ApplicationNotSubmittedException;
import com.automarriage.storage.DocumentPolicyException;
import com.automarriage.storage.DocumentStorageException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiExceptionHandler {
  @ExceptionHandler(DocumentPolicyException.class)
  ResponseEntity<ApiError> documentPolicy(DocumentPolicyException exception) {
    HttpStatus status = "DOCUMENT_TOO_LARGE".equals(exception.getMessage())
        ? HttpStatus.PAYLOAD_TOO_LARGE : HttpStatus.BAD_REQUEST;
    return ResponseEntity.status(status).body(new ApiError(exception.getMessage(), "Document rejected"));
  }

  @ExceptionHandler(DocumentStorageException.class)
  ResponseEntity<ApiError> documentStorage(DocumentStorageException exception) {
    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
        .body(new ApiError("DOCUMENT_STORAGE_UNAVAILABLE", "Document storage unavailable"));
  }

  @ExceptionHandler(AuthenticationException.class)
  ResponseEntity<ApiError> authentication(AuthenticationException exception) {
    HttpStatus status = switch (exception.code()) {
      case "INVALID_AUTH_REQUEST", "CONFLICTING_AUTH_CREDENTIALS" -> HttpStatus.BAD_REQUEST;
      case "OTP_CHALLENGE_NOT_FOUND" -> HttpStatus.NOT_FOUND;
      case "AUTH_RATE_LIMITED" -> HttpStatus.TOO_MANY_REQUESTS;
      case "OTP_CHALLENGE_EXPIRED", "OTP_ATTEMPTS_EXCEEDED", "INVALID_OTP" -> HttpStatus.UNAUTHORIZED;
      case "AUTHENTICATION_REQUIRED", "SESSION_EXPIRED", "SESSION_REVOKED" -> HttpStatus.UNAUTHORIZED;
      default -> HttpStatus.UNAUTHORIZED;
    };
    return ResponseEntity.status(status).body(new ApiError(exception.code(), exception.getMessage()));
  }

  @ExceptionHandler(SubmissionNotReadyException.class)
  ResponseEntity<ApiError> submissionReadiness(SubmissionNotReadyException exception) {
    var errors = exception.violations().stream()
        .map(v -> new ApiError.FieldError(v.code(), v.field(), v.message()))
        .toList();
    return ResponseEntity.badRequest().body(
        new ApiError("SUBMISSION_NOT_READY", exception.getMessage(), errors));
  }

  @ExceptionHandler(InvalidIdempotencyKeyException.class)
  ResponseEntity<ApiError> invalidIdempotencyKey(InvalidIdempotencyKeyException exception) {
    return ResponseEntity.badRequest()
        .body(new ApiError("INVALID_IDEMPOTENCY_KEY", exception.getMessage()));
  }

  @ExceptionHandler(IdempotencyKeyReusedException.class)
  ResponseEntity<ApiError> idempotencyKeyReused(IdempotencyKeyReusedException exception) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(new ApiError("IDEMPOTENCY_KEY_REUSED", exception.getMessage()));
  }

  @ExceptionHandler(InvalidLifecycleTransitionException.class)
  ResponseEntity<ApiError> invalidLifecycle(InvalidLifecycleTransitionException exception) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(new ApiError("INVALID_LIFECYCLE_TRANSITION", exception.getMessage()));
  }

  @ExceptionHandler(ApplicationNotSubmittedException.class)
  ResponseEntity<ApiError> applicationNotSubmitted(ApplicationNotSubmittedException exception) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(new ApiError("APPLICATION_NOT_SUBMITTED", exception.getMessage()));
  }

  @ExceptionHandler(StaleApplicationVersionException.class)
  ResponseEntity<ApiError> staleVersion(StaleApplicationVersionException exception) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(new ApiError("STALE_APPLICATION_VERSION", exception.getMessage()));
  }

  @ExceptionHandler(EvidenceException.class)
  ResponseEntity<ApiError> evidence(EvidenceException exception) {
    HttpStatus status = switch (exception.code()) {
      case "STALE_EVIDENCE_VERSION", "APPLICATION_STATE_CONFLICT" -> HttpStatus.CONFLICT;
      default -> HttpStatus.BAD_REQUEST;
    };
    return ResponseEntity.status(status).body(new ApiError(exception.code(), exception.getMessage()));
  }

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

  @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
  ResponseEntity<ApiError> unreadable(Exception exception, HttpServletRequest request) {
    if (exception instanceof MethodArgumentTypeMismatchException mismatch
        && mismatch.getRequiredType() == EvidenceType.class
        && request.getRequestURI().contains("/evidence/")) {
      return ResponseEntity.badRequest()
          .body(new ApiError("EVIDENCE_TYPE_INVALID", "Evidence type is invalid"));
    }
    boolean authenticationRequest = request.getRequestURI().startsWith("/api/auth/");
    return ResponseEntity.badRequest().body(new ApiError(
        authenticationRequest ? "INVALID_AUTH_REQUEST" : "INVALID_REQUEST",
        authenticationRequest ? "Invalid authentication request" : "Request body is invalid"));
  }

  @ExceptionHandler(ResponseStatusException.class)
  ResponseEntity<ApiError> status(ResponseStatusException exception) {
    String message = exception.getReason() == null ? "Request failed" : exception.getReason();
    return ResponseEntity.status(exception.getStatusCode())
        .body(new ApiError(exception.getStatusCode().toString(), message, List.of()));
  }
}
