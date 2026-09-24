package com.automarriage.snapshot;

import com.automarriage.auth.AuthenticationResolver;
import com.automarriage.evidence.EvidenceType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/applications/{applicationId}/submissions")
public class SubmissionSnapshotController {
  private final SubmissionSnapshotService service;
  private final AuthenticationResolver authentication;

  public SubmissionSnapshotController(SubmissionSnapshotService service, AuthenticationResolver authentication) {
    this.service = service;
    this.authentication = authentication;
  }

  @GetMapping("/latest")
  @Operation(summary = "Get the latest submitted application snapshot",
      security = {@SecurityRequirement(name = "bearerAuth"), @SecurityRequirement(name = "sessionCookie")})
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Latest submission snapshot"),
      @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "404", description = "Application not found", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "409", description = "Application has not been submitted", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class)))
  })
  SubmissionSnapshotResponse latest(HttpServletRequest request, @PathVariable UUID applicationId) {
    return service.getLatest(authentication.resolve(request), applicationId);
  }

  @GetMapping("/{submissionNumber}")
  @Operation(summary = "Get a numbered submitted application snapshot",
      security = {@SecurityRequirement(name = "bearerAuth"), @SecurityRequirement(name = "sessionCookie")})
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Selected submission snapshot"),
      @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "404", description = "Application or submission not found", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "409", description = "Application has not been submitted", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class)))
  })
  SubmissionSnapshotResponse byNumber(
      HttpServletRequest request, @PathVariable UUID applicationId, @PathVariable int submissionNumber) {
    return service.getByNumber(authentication.resolve(request), applicationId, submissionNumber);
  }

  @GetMapping("/{submissionNumber}/documents/{type}")
  @Operation(summary = "Stream a submitted document from an immutable submission snapshot",
      security = {@SecurityRequirement(name = "bearerAuth"), @SecurityRequirement(name = "sessionCookie")})
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Document content"),
      @ApiResponse(responseCode = "400", description = "Invalid disposition", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "404", description = "Application, submission, or document not found", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "409", description = "Application has not been submitted", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class)))
  })
  ResponseEntity<InputStreamResource> document(
      HttpServletRequest request,
      @PathVariable UUID applicationId,
      @PathVariable int submissionNumber,
      @PathVariable EvidenceType type,
      @RequestParam(defaultValue = "inline") String disposition) {
    var download = service.openDocument(
        authentication.resolve(request), applicationId, submissionNumber, type, disposition);
    var contentDisposition = "attachment".equals(disposition)
        ? ContentDisposition.attachment().filename(download.filename()).build()
        : ContentDisposition.inline().filename(download.filename()).build();
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(download.mediaType()))
        .contentLength(download.sizeBytes())
        .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
        .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition.toString())
        .header("X-Content-Type-Options", "nosniff")
        .body(new InputStreamResource(download.content()));
  }
}
