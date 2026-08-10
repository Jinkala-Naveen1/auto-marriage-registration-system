package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class AuthPropertiesTest {
  @Test
  void defaultsMatchTheApprovedAuthenticationPolicy() {
    var properties = AuthProperties.defaults();

    assertThat(properties.challengeTtl()).isEqualTo(Duration.ofMinutes(5));
    assertThat(properties.maximumAttempts()).isEqualTo(5);
    assertThat(properties.resendCooldown()).isEqualTo(Duration.ofSeconds(30));
    assertThat(properties.sessionIdleTtl()).isEqualTo(Duration.ofMinutes(30));
    assertThat(properties.sessionAbsoluteTtl()).isEqualTo(Duration.ofHours(12));
  }
}
