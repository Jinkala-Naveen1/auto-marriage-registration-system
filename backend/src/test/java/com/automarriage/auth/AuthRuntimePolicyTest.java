package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mock.env.MockEnvironment;

class AuthRuntimePolicyTest {
  @Test
  void rejectsInsecureDevelopmentFlagsOutsideAnExplicitLocalOrTestEnvironment() {
    var environment = new MockEnvironment();
    var insecure = new AuthProperties(
        java.time.Duration.ofMinutes(5), 5, java.time.Duration.ofSeconds(30),
        java.time.Duration.ofMinutes(30), java.time.Duration.ofHours(12),
        "AMRS_SESSION", "AMRS_CSRF", "otp-pepper", "source-pepper", false, true);

    assertThatThrownBy(() -> AuthRuntimePolicy.validate(environment, insecure))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("local or test");
  }

  @Test
  void allowsInsecureDevelopmentFlagsOnlyWithAnExplicitLocalOrTestEnvironmentMarker() {
    var insecure = new AuthProperties(
        java.time.Duration.ofMinutes(5), 5, java.time.Duration.ofSeconds(30),
        java.time.Duration.ofMinutes(30), java.time.Duration.ofHours(12),
        "AMRS_SESSION", "AMRS_CSRF", "otp-pepper", "source-pepper", false, true);

    var local = new MockEnvironment();
    local.setActiveProfiles("local");
    var test = new MockEnvironment();
    test.setActiveProfiles("test");

    assertThatCode(() -> AuthRuntimePolicy.validate(local, insecure)).doesNotThrowAnyException();
    assertThatCode(() -> AuthRuntimePolicy.validate(test, insecure)).doesNotThrowAnyException();
  }

  @Test
  void rejectsInsecureDevelopmentFlagsDuringProductionContextStartup() {
    var context = new AnnotationConfigApplicationContext();
    context.getEnvironment().setActiveProfiles("production");
    context.registerBean(AuthProperties.class, () -> new AuthProperties(
        java.time.Duration.ofMinutes(5), 5, java.time.Duration.ofSeconds(30),
        java.time.Duration.ofMinutes(30), java.time.Duration.ofHours(12),
        "AMRS_SESSION", "AMRS_CSRF", "otp-pepper", "source-pepper", false, true));
    context.register(AuthRuntimePolicy.class);

    try {
      assertThatThrownBy(context::refresh)
          .hasRootCauseInstanceOf(IllegalStateException.class)
          .hasRootCauseMessage("Insecure authentication settings require an explicit local or test profile");
    } finally {
      context.close();
    }
  }
}
