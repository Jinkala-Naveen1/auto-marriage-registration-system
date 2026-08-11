package com.automarriage.auth;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties("app.auth")
@Validated
public record AuthProperties(
    @NotNull Duration challengeTtl,
    @Min(1) int maximumAttempts,
    @NotNull Duration resendCooldown,
    @NotNull Duration sessionIdleTtl,
    @NotNull Duration sessionAbsoluteTtl,
    @NotBlank String sessionCookieName,
    @NotBlank String csrfCookieName,
    @NotBlank String otpHashPepper,
    @NotBlank String requestSourcePepper,
    boolean secureCookies,
    boolean developmentOtpEnabled) {
  public AuthProperties {
    requirePositive(challengeTtl, "challengeTtl");
    requirePositive(resendCooldown, "resendCooldown");
    requirePositive(sessionIdleTtl, "sessionIdleTtl");
    requirePositive(sessionAbsoluteTtl, "sessionAbsoluteTtl");
    if (sessionIdleTtl != null && sessionAbsoluteTtl != null
        && sessionIdleTtl.compareTo(sessionAbsoluteTtl) > 0) {
      throw new IllegalArgumentException("sessionIdleTtl must not exceed sessionAbsoluteTtl");
    }
  }

  private static void requirePositive(Duration value, String propertyName) {
    if (value != null && (value.isZero() || value.isNegative())) {
      throw new IllegalArgumentException(propertyName + " must be positive");
    }
  }

  public static AuthProperties defaults() {
    return new AuthProperties(
        Duration.ofMinutes(5),
        5,
        Duration.ofSeconds(30),
        Duration.ofMinutes(30),
        Duration.ofHours(12),
        "AMRS_SESSION",
        "AMRS_CSRF",
        "test-only-otp-pepper",
        "test-only-request-source-pepper",
        true,
        false);
  }
}
