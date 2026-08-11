package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.PostgresIntegrationTest;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class AuthPropertiesTest extends PostgresIntegrationTest {
  @Autowired AuthProperties configuredProperties;

  @Test
  void defaultsMatchTheApprovedAuthenticationPolicy() {
    var properties = AuthProperties.defaults();

    assertThat(properties.challengeTtl()).isEqualTo(Duration.ofMinutes(5));
    assertThat(properties.maximumAttempts()).isEqualTo(5);
    assertThat(properties.resendCooldown()).isEqualTo(Duration.ofSeconds(30));
    assertThat(properties.sessionIdleTtl()).isEqualTo(Duration.ofMinutes(30));
    assertThat(properties.sessionAbsoluteTtl()).isEqualTo(Duration.ofHours(12));
    assertThat(properties.otpHashPepper()).isEqualTo("test-only-otp-pepper");
    assertThat(properties.requestSourcePepper()).isEqualTo("test-only-request-source-pepper");
  }

  @Test
  void testRuntimeBindsTheCompleteAuthenticationPolicyWithDevelopmentOverrides() {
    assertThat(configuredProperties.challengeTtl()).isEqualTo(Duration.ofMinutes(5));
    assertThat(configuredProperties.maximumAttempts()).isEqualTo(5);
    assertThat(configuredProperties.resendCooldown()).isEqualTo(Duration.ofSeconds(30));
    assertThat(configuredProperties.sessionIdleTtl()).isEqualTo(Duration.ofMinutes(30));
    assertThat(configuredProperties.sessionAbsoluteTtl()).isEqualTo(Duration.ofHours(12));
    assertThat(configuredProperties.sessionCookieName()).isEqualTo("AMRS_SESSION");
    assertThat(configuredProperties.csrfCookieName()).isEqualTo("AMRS_CSRF");
    assertThat(configuredProperties.otpHashPepper()).isEqualTo("test-only-otp-pepper");
    assertThat(configuredProperties.requestSourcePepper()).isEqualTo("test-only-request-source-pepper");
    assertThat(configuredProperties.secureCookies()).isFalse();
    assertThat(configuredProperties.developmentOtpEnabled()).isTrue();
  }

  @Test
  void rejectsNonPositiveDurationsAndIdleLifetimesLongerThanAbsoluteLifetimes() {
    assertThatThrownBy(() -> new AuthProperties(
        Duration.ZERO, 5, Duration.ofSeconds(30), Duration.ofMinutes(30), Duration.ofHours(12),
        "AMRS_SESSION", "AMRS_CSRF", "otp-pepper", "source-pepper", true, false))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new AuthProperties(
        Duration.ofMinutes(5), 5, Duration.ofSeconds(-1), Duration.ofMinutes(30), Duration.ofHours(12),
        "AMRS_SESSION", "AMRS_CSRF", "otp-pepper", "source-pepper", true, false))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new AuthProperties(
        Duration.ofMinutes(5), 5, Duration.ofSeconds(30), Duration.ofHours(13), Duration.ofHours(12),
        "AMRS_SESSION", "AMRS_CSRF", "otp-pepper", "source-pepper", true, false))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
