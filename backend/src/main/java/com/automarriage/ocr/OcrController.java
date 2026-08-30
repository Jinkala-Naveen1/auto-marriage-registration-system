package com.automarriage.ocr;

import com.automarriage.auth.AuthenticationResolver;
import com.automarriage.api.ApplicationResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/applications/{applicationId}/ocr-extractions")
public class OcrController {
  private final OcrExtractionService service;
  private final AuthenticationResolver authentication;

  public OcrController(OcrExtractionService service, AuthenticationResolver authentication) {
    this.service = service;
    this.authentication = authentication;
  }

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Upload a document and extract reviewable OCR candidates",
      security = {@SecurityRequirement(name = "bearerAuth"), @SecurityRequirement(name = "sessionCookie")})
  @Parameter(name = "X-CSRF-Token", in = ParameterIn.HEADER,
      description = "Required for cookie-authenticated requests; not required for bearer-only requests.")
  public OcrExtractionResponse extract(HttpServletRequest request,
      @PathVariable UUID applicationId,
      @RequestParam OcrDocumentKind documentKind,
      @RequestParam(required = false) UUID witnessId,
      @RequestParam MultipartFile file) {
    return service.extract(authentication.resolve(request), applicationId, documentKind, witnessId, file);
  }

  @GetMapping("/{extractionId}")
  @Operation(summary = "Read an owned OCR extraction",
      security = {@SecurityRequirement(name = "bearerAuth"), @SecurityRequirement(name = "sessionCookie")})
  public OcrExtractionResponse get(HttpServletRequest request,
      @PathVariable UUID applicationId, @PathVariable UUID extractionId) {
    return service.get(authentication.resolve(request), applicationId, extractionId);
  }

  @PostMapping("/{extractionId}/confirm")
  @Operation(summary = "Apply explicitly reviewed OCR values to the owned draft",
      security = {@SecurityRequirement(name = "bearerAuth"), @SecurityRequirement(name = "sessionCookie")})
  public ApplicationResponse confirm(HttpServletRequest request, @PathVariable UUID applicationId,
      @PathVariable UUID extractionId, @RequestHeader("If-Match") String ifMatch,
      @RequestBody ConfirmOcrExtractionRequest body) {
    return service.confirm(authentication.resolve(request), applicationId, extractionId,
        expectedVersion(ifMatch), body);
  }

  private static long expectedVersion(String value) {
    try {
      String normalized = value.strip();
      if (normalized.startsWith("\"") && normalized.endsWith("\""))
        normalized = normalized.substring(1, normalized.length() - 1);
      return Long.parseLong(normalized);
    } catch (RuntimeException failure) {
      throw new OcrException("OCR_REVIEW_INVALID", "If-Match must contain the application version", failure);
    }
  }
}
