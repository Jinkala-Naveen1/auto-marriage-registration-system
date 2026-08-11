package com.automarriage.auth;

import com.automarriage.api.ApiError;
import com.automarriage.auth.AuthApiModels.ChallengeRequest;
import com.automarriage.auth.AuthApiModels.LegacyVerifyRequest;
import com.automarriage.auth.AuthApiModels.SessionResponse;
import com.automarriage.auth.AuthApiModels.VerifyRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@SecurityScheme(
    name = "bearerAuth",
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "opaque",
    description = "Opaque mobile session credential supplied in the Authorization header.")
@SecurityScheme(
    name = "sessionCookie",
    type = SecuritySchemeType.APIKEY,
    in = SecuritySchemeIn.COOKIE,
    paramName = "AMRS_SESSION",
    description = "HttpOnly browser session cookie; unsafe requests also require X-CSRF-Token.")
public class AuthenticationController {
  private final OtpChallengeService challenges;
  private final AuthenticationService authentication;
  private final AuthenticationResolver resolver;
  private final CredentialHasher hasher;
  private final AuthProperties properties;

  public AuthenticationController(
      OtpChallengeService challenges,
      AuthenticationService authentication,
      AuthenticationResolver resolver,
      CredentialHasher hasher,
      AuthProperties properties) {
    this.challenges = challenges;
    this.authentication = authentication;
    this.resolver = resolver;
    this.hasher = hasher;
    this.properties = properties;
  }

  @Operation(summary = "Create an OTP challenge")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OTP challenge created",
          content = @Content(schema = @Schema(implementation = AuthApiModels.ChallengeResponse.class))),
      @ApiResponse(responseCode = "400", description = "Invalid authentication request",
          content = @Content(schema = @Schema(implementation = ApiError.class))),
      @ApiResponse(responseCode = "429", description = "OTP challenge request rate limited",
          content = @Content(schema = @Schema(implementation = ApiError.class)))
  })
  @PostMapping("/auth/otp-challenges")
  AuthApiModels.ChallengeResponse issue(
      @RequestBody ChallengeRequest request, HttpServletRequest servletRequest) {
    if (request == null) throw invalidRequest();
    var challenge = challenges.issue(
        request.mobileNumber(), request.clientType(), requestSourceKey(servletRequest));
    return new AuthApiModels.ChallengeResponse(
        challenge.challengeRef(), challenge.maskedDestination(), challenge.expiresAt());
  }

  @Operation(summary = "Verify an OTP challenge")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Session created",
          content = @Content(schema = @Schema(implementation = SessionResponse.class))),
      @ApiResponse(responseCode = "400", description = "Invalid authentication request",
          content = @Content(schema = @Schema(implementation = ApiError.class))),
      @ApiResponse(responseCode = "401", description = "OTP verification failed",
          content = @Content(schema = @Schema(implementation = ApiError.class))),
      @ApiResponse(responseCode = "404", description = "OTP challenge not found",
          content = @Content(schema = @Schema(implementation = ApiError.class)))
  })
  @PostMapping("/auth/otp-challenges/{challengeRef}/verify")
  ResponseEntity<SessionResponse> verify(
      @PathVariable UUID challengeRef, @RequestBody VerifyRequest request) {
    if (request == null) throw invalidRequest();
    return verificationResponse(authentication.verify(challengeRef, request.otp()));
  }

  @Operation(
      summary = "Read the current session",
      security = {@SecurityRequirement(name = "bearerAuth"), @SecurityRequirement(name = "sessionCookie")})
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Current session",
          content = @Content(schema = @Schema(implementation = SessionResponse.class))),
      @ApiResponse(responseCode = "400", description = "Conflicting credentials",
          content = @Content(schema = @Schema(implementation = ApiError.class))),
      @ApiResponse(responseCode = "401", description = "Authentication required or session unavailable",
          content = @Content(schema = @Schema(implementation = ApiError.class)))
  })
  @GetMapping("/auth/session")
  SessionResponse session(HttpServletRequest request) {
    return response(resolver.resolve(request), null);
  }

  @Operation(
      summary = "Log out the current session",
      security = {@SecurityRequirement(name = "bearerAuth"), @SecurityRequirement(name = "sessionCookie")},
      parameters = @Parameter(
          name = "X-CSRF-Token",
          in = ParameterIn.HEADER,
          description = "Required for cookie-authenticated logout; not required for bearer-only logout."))
  @ApiResponses({
      @ApiResponse(responseCode = "204", description = "Session revoked"),
      @ApiResponse(responseCode = "400", description = "Conflicting credentials",
          content = @Content(schema = @Schema(implementation = ApiError.class))),
      @ApiResponse(responseCode = "403", description = "CSRF validation failed for cookie authentication",
          content = @Content(schema = @Schema(implementation = ApiError.class)))
  })
  @PostMapping("/auth/logout")
  ResponseEntity<Void> logout(HttpServletRequest request) {
    boolean bearerLogout = AuthenticationResolver.bearerCredential(
        request.getHeader(HttpHeaders.AUTHORIZATION)) != null;
    AuthenticatedPrincipal principal = null;
    try {
      principal = resolver.resolve(request);
      authentication.logout(principal.sessionId());
    } catch (AuthenticationException exception) {
      if (!"SESSION_REVOKED".equals(exception.code()) && !"SESSION_EXPIRED".equals(exception.code())
          && !"AUTHENTICATION_REQUIRED".equals(exception.code())) throw exception;
    }
    return ResponseEntity.noContent()
        .headers(!bearerLogout
            ? clearedCookies() : new HttpHeaders())
        .build();
  }

  @Operation(deprecated = true, summary = "Deprecated mobile OTP challenge adapter")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OTP challenge created",
          content = @Content(schema = @Schema(implementation = AuthApiModels.ChallengeResponse.class))),
      @ApiResponse(responseCode = "400", description = "Invalid authentication request",
          content = @Content(schema = @Schema(implementation = ApiError.class))),
      @ApiResponse(responseCode = "429", description = "OTP challenge request rate limited",
          content = @Content(schema = @Schema(implementation = ApiError.class)))
  })
  @PostMapping("/auth/request-otp")
  AuthApiModels.ChallengeResponse requestOtp(
      @RequestBody ChallengeRequest request, HttpServletRequest servletRequest) {
    if (request == null) throw invalidRequest();
    var challenge = challenges.issue(
        request.mobileNumber(), ClientType.MOBILE, requestSourceKey(servletRequest));
    return new AuthApiModels.ChallengeResponse(
        challenge.challengeRef(), challenge.maskedDestination(), challenge.expiresAt());
  }

  @Operation(deprecated = true, summary = "Deprecated mobile OTP verification adapter")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Session created",
          content = @Content(schema = @Schema(implementation = SessionResponse.class))),
      @ApiResponse(responseCode = "400", description = "Invalid authentication request",
          content = @Content(schema = @Schema(implementation = ApiError.class))),
      @ApiResponse(responseCode = "401", description = "OTP verification failed",
          content = @Content(schema = @Schema(implementation = ApiError.class))),
      @ApiResponse(responseCode = "429", description = "OTP challenge request rate limited",
          content = @Content(schema = @Schema(implementation = ApiError.class)))
  })
  @PostMapping("/auth/verify-otp")
  ResponseEntity<SessionResponse> legacyVerify(
      @RequestBody LegacyVerifyRequest request, HttpServletRequest servletRequest) {
    if (request == null) throw invalidRequest();
    var challenge = challenges.issue(
        request.mobileNumber(), ClientType.MOBILE, requestSourceKey(servletRequest));
    return verificationResponse(authentication.verify(challenge.challengeRef(), request.otp()));
  }

  @Operation(
      deprecated = true,
      summary = "Deprecated alias for the current session",
      security = {@SecurityRequirement(name = "bearerAuth"), @SecurityRequirement(name = "sessionCookie")})
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Current session",
          content = @Content(schema = @Schema(implementation = SessionResponse.class))),
      @ApiResponse(responseCode = "400", description = "Conflicting credentials",
          content = @Content(schema = @Schema(implementation = ApiError.class))),
      @ApiResponse(responseCode = "401", description = "Authentication required or session unavailable",
          content = @Content(schema = @Schema(implementation = ApiError.class)))
  })
  @GetMapping("/me")
  SessionResponse me(HttpServletRequest request) {
    return session(request);
  }

  private ResponseEntity<SessionResponse> verificationResponse(SessionCredentials credentials) {
    String token = credentials.clientType() == ClientType.MOBILE
        ? credentials.sessionCredential() : null;
    if (credentials.clientType() != ClientType.WEB) {
      return ResponseEntity.ok(response(credentials.principal(), token));
    }
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, sessionCookie(credentials.sessionCredential()).toString())
        .header(HttpHeaders.SET_COOKIE, csrfCookie(credentials.csrfCredential()).toString())
        .body(response(credentials.principal(), null));
  }

  private SessionResponse response(AuthenticatedPrincipal principal, String token) {
    return new SessionResponse(
        principal.userId(), principal.mobileNumber(), principal.role(), principal.clientType(), token);
  }

  private HttpHeaders clearedCookies() {
    var headers = new HttpHeaders();
    headers.add(HttpHeaders.SET_COOKIE, clearedSessionCookie().toString());
    headers.add(HttpHeaders.SET_COOKIE, clearedCsrfCookie().toString());
    return headers;
  }

  private ResponseCookie sessionCookie(String value) {
    return ResponseCookie.from(properties.sessionCookieName(), value)
        .httpOnly(true).secure(properties.secureCookies()).sameSite("Lax").path("/").build();
  }

  private ResponseCookie csrfCookie(String value) {
    return ResponseCookie.from(properties.csrfCookieName(), value)
        .httpOnly(false).secure(properties.secureCookies()).sameSite("Lax").path("/").build();
  }

  private ResponseCookie clearedSessionCookie() {
    return ResponseCookie.from(properties.sessionCookieName(), "")
        .httpOnly(true).secure(properties.secureCookies()).sameSite("Lax").path("/").maxAge(0).build();
  }

  private ResponseCookie clearedCsrfCookie() {
    return ResponseCookie.from(properties.csrfCookieName(), "")
        .httpOnly(false).secure(properties.secureCookies()).sameSite("Lax").path("/").maxAge(0).build();
  }

  private RequestSourceKey requestSourceKey(HttpServletRequest request) {
    String remoteAddress = request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    return RequestSourceKey.fromTrustedInput(remoteAddress, hasher, properties);
  }

  private static AuthenticationException invalidRequest() {
    return new AuthenticationException("INVALID_AUTH_REQUEST", "Invalid authentication request");
  }
}
