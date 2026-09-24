package com.automarriage.ocr;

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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/applications/{applicationId}/evidence/{type}/extraction")
public class DocumentExtractionController {
  private final DocumentExtractionQueryService service;
  private final AuthenticationResolver authentication;

  public DocumentExtractionController(DocumentExtractionQueryService service, AuthenticationResolver authentication) {
    this.service = service;
    this.authentication = authentication;
  }

  @GetMapping
  @Operation(summary = "Get the auto-extraction status and fields for one uploaded evidence document",
      security = {@SecurityRequirement(name = "bearerAuth"), @SecurityRequirement(name = "sessionCookie")})
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Extraction status and, once complete, extracted fields"),
      @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "404", description = "Application or evidence not found", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class)))
  })
  DocumentExtractionResponse extraction(
      HttpServletRequest request, @PathVariable UUID applicationId, @PathVariable EvidenceType type) {
    return service.getExtraction(authentication.resolve(request), applicationId, type);
  }
}
