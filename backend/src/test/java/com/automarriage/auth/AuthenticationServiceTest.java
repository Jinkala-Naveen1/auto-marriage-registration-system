package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.PostgresIntegrationTest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
@Import(AuthenticationServiceTest.MutableClockConfiguration.class)
class AuthenticationServiceTest extends PostgresIntegrationTest {
  private static final Instant NOW = Instant.parse("2026-08-10T10:15:30Z");

  @Autowired AuthenticationService service;
  @Autowired OtpChallengeService challenges;
  @Autowired MutableClock clock;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearAuthenticationData() {
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
    clock.set(NOW);
  }

  @Test
  void webVerificationCreatesCookieAndCsrfCredentialsButMobileCreatesBearerOnly() {
    var webChallenge = challenges.issue("9876543210", ClientType.WEB, source("web"));
    var mobileChallenge = challenges.issue("9876543211", ClientType.MOBILE, source("mobile"));

    var web = service.verify(webChallenge.challengeRef(), "123456");
    var mobile = service.verify(mobileChallenge.challengeRef(), "123456");

    assertThat(web.clientType()).isEqualTo(ClientType.WEB);
    assertThat(web.sessionCredential()).isNotBlank();
    assertThat(web.csrfCredential()).isNotBlank();
    assertThat(mobile.clientType()).isEqualTo(ClientType.MOBILE);
    assertThat(mobile.sessionCredential()).isNotBlank();
    assertThat(mobile.csrfCredential()).isNull();
  }

  @Test
  void resolutionSlidesIdleExpiryWithoutExtendingPastAbsoluteExpiry() {
    var challenge = challenges.issue("9876543212", ClientType.MOBILE, source("sliding"));
    var issued = service.verify(challenge.challengeRef(), "123456");

    clock.advance(Duration.ofMinutes(29));
    var principal = service.resolve(issued.sessionCredential());

    assertThat(principal.userId()).isEqualTo(issued.principal().userId());
    assertThat(jdbc.queryForObject("select idle_expires_at from auth_sessions where id = ?",
        Instant.class, principal.sessionId())).isEqualTo(NOW.plus(Duration.ofMinutes(59)));

    for (int access = 0; access < 23; access++) {
      clock.advance(Duration.ofMinutes(29));
      service.resolve(issued.sessionCredential());
    }

    assertThat(jdbc.queryForObject("select idle_expires_at from auth_sessions where id = ?",
        Instant.class, principal.sessionId())).isEqualTo(NOW.plus(Duration.ofHours(12)));
  }

  @Test
  void revokedIdleExpiredAndAbsoluteExpiredSessionsAreRejectedWithStableCodes() {
    var revoked = issueMobile("9876543213", "revoked");
    var revokedPrincipal = service.resolve(revoked.sessionCredential());
    service.logout(revokedPrincipal.sessionId());

    assertAuthenticationError(() -> service.resolve(revoked.sessionCredential()), "SESSION_REVOKED");

    var idleExpired = issueMobile("9876543214", "idle-expired");
    clock.advance(Duration.ofMinutes(30));
    assertAuthenticationError(() -> service.resolve(idleExpired.sessionCredential()), "SESSION_EXPIRED");

    clock.set(NOW);
    var absoluteExpired = issueMobile("9876543215", "absolute-expired");
    clock.advance(Duration.ofHours(12));
    assertAuthenticationError(() -> service.resolve(absoluteExpired.sessionCredential()), "SESSION_EXPIRED");
  }

  @Test
  void logoutIsIdempotentAfterRevokingTheSession() {
    var issued = issueMobile("9876543216", "logout");
    var principal = service.resolve(issued.sessionCredential());

    service.logout(principal.sessionId());
    service.logout(principal.sessionId());

    assertAuthenticationError(() -> service.resolve(issued.sessionCredential()), "SESSION_REVOKED");
  }

  private SessionCredentials issueMobile(String mobileNumber, String source) {
    var challenge = challenges.issue(mobileNumber, ClientType.MOBILE, source(source));
    return service.verify(challenge.challengeRef(), "123456");
  }

  private static RequestSourceKey source(String value) {
    return RequestSourceKey.fromTrustedInput(value, new CredentialHasher(), AuthProperties.defaults());
  }

  private static void assertAuthenticationError(ThrowingRunnable action, String code) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(AuthenticationException.class,
            error -> assertThat(error.code()).isEqualTo(code));
  }

  @FunctionalInterface
  private interface ThrowingRunnable {
    void run();
  }

  @TestConfiguration
  static class MutableClockConfiguration {
    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock(NOW);
    }
  }

  static final class MutableClock extends Clock {
    private final AtomicReference<Instant> current;

    MutableClock(Instant instant) {
      current = new AtomicReference<>(instant);
    }

    void set(Instant instant) {
      current.set(instant);
    }

    void advance(Duration duration) {
      current.updateAndGet(instant -> instant.plus(duration));
    }

    @Override
    public ZoneOffset getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(java.time.ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return current.get();
    }
  }
}
