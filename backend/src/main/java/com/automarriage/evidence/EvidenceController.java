package com.automarriage.evidence;

import com.automarriage.auth.AuthenticationResolver;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class EvidenceController {
  private final EvidenceService service;
  private final DeclarationService declarations;
  private final AuthenticationResolver authentication;

  public EvidenceController(
      EvidenceService service, DeclarationService declarations, AuthenticationResolver authentication) {
    this.service = service;
    this.declarations = declarations;
    this.authentication = authentication;
  }

  @GetMapping("/applications/{applicationId}/evidence")
  @Operation(summary = "List citizen evidence metadata",
      security = {@SecurityRequirement(name = "bearerAuth"), @SecurityRequirement(name = "sessionCookie")})
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Evidence metadata listed"),
      @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "403", description = "Citizen role required", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "404", description = "Application not found", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class)))
  })
  List<EvidenceResponse> list(HttpServletRequest request, @PathVariable UUID applicationId) {
    return service.list(authentication.resolve(request), applicationId);
  }

  @PutMapping("/applications/{applicationId}/evidence/{type}")
  @ResponseStatus(HttpStatus.OK)
  @Operation(summary = "Provide or replace citizen evidence metadata")
  @SecurityRequirement(name = "bearerAuth")
  @SecurityRequirement(name = "sessionCookie")
  @Parameter(name = "X-CSRF-Token", in = ParameterIn.HEADER,
      description = "Required for cookie-authenticated requests; not required for bearer-only requests.")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Evidence metadata provided"),
      @ApiResponse(responseCode = "400", description = "Invalid evidence metadata",
          content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "403", description = "Citizen role and CSRF required", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "404", description = "Application not found", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "409", description = "Stale evidence version or application state conflict", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class)))
  })
  EvidenceResponse provide(
      HttpServletRequest request,
      @PathVariable UUID applicationId,
      @PathVariable EvidenceType type,
      @RequestBody ProvideEvidenceRequest body) {
    return service.provide(authentication.resolve(request), applicationId, type, body);
  }

  @PutMapping("/applications/{applicationId}/declarations")
  @ResponseStatus(HttpStatus.OK)
  @Operation(summary = "Accept all required citizen declarations")
  @SecurityRequirement(name = "bearerAuth")
  @SecurityRequirement(name = "sessionCookie")
  @Parameter(name = "X-CSRF-Token", in = ParameterIn.HEADER,
      description = "Required for cookie-authenticated requests; not required for bearer-only requests.")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Declarations accepted"),
      @ApiResponse(responseCode = "400", description = "Declarations must be accepted together",
          content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "403", description = "Citizen role and CSRF required", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "404", description = "Application not found", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "409", description = "Application state conflict", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class)))
  })
  List<DeclarationResponse> acceptDeclarations(
      HttpServletRequest request,
      @PathVariable UUID applicationId,
      @RequestBody AcceptDeclarationsRequest body) {
    return declarations.acceptAll(authentication.resolve(request), applicationId, body);
  }

  @PostMapping("/registrar/applications/{applicationId}/evidence/{type}/review")
  @ResponseStatus(HttpStatus.OK)
  @Operation(summary = "Review one submitted evidence item")
  @SecurityRequirement(name = "bearerAuth")
  @SecurityRequirement(name = "sessionCookie")
  @Parameter(name = "X-CSRF-Token", in = ParameterIn.HEADER,
      description = "Required for cookie-authenticated requests; not required for bearer-only requests.")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Evidence reviewed"),
      @ApiResponse(responseCode = "400", description = "Invalid evidence review",
          content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "403", description = "Registrar role and CSRF required", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "404", description = "Application not found", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class))),
      @ApiResponse(responseCode = "409", description = "Stale evidence version or application state conflict", content = @Content(schema = @Schema(implementation = com.automarriage.api.ApiError.class)))
  })
  EvidenceResponse review(
      HttpServletRequest request,
      @PathVariable UUID applicationId,
      @PathVariable EvidenceType type,
      @RequestBody ReviewEvidenceRequest body) {
    return service.review(authentication.resolve(request), applicationId, type, body);
  }
}
