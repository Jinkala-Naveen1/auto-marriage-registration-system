package com.automarriage.auth;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;

public final class AuthApiModels {
  private AuthApiModels() {}

  public record ChallengeRequest(String mobileNumber, ClientType clientType) {}

  public record VerifyRequest(String otp) {}

  public record LegacyVerifyRequest(String mobileNumber, String otp) {}

  public record ChallengeResponse(UUID challengeRef, String maskedDestination, Instant expiresAt) {}

  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record SessionResponse(
      UUID userId, String mobileNumber, String role, ClientType clientType, String token) {}
}
