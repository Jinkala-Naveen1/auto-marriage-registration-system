package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.PostgresIntegrationTest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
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
  @Autowired SessionRepository sessions;
  @Autowired com.automarriage.persistence.UserRepository users;
  @Autowired CredentialHasher hasher;
  @Autowired AuthProperties properties;
  @Autowired PausingSessionRepository racedSessions;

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
    assertThat(jdbc.queryForObject("select credential_hash from auth_sessions where id = ?",
        String.class, web.principal().sessionId()))
        .matches("[0-9a-f]{64}").doesNotContain(web.sessionCredential());
    assertThat(jdbc.queryForObject("select csrf_hash from auth_sessions where id = ?",
        String.class, web.principal().sessionId()))
        .matches("[0-9a-f]{64}").doesNotContain(web.csrfCredential());
    assertThat(jdbc.queryForObject("select credential_hash from auth_sessions where id = ?",
        String.class, mobile.principal().sessionId()))
        .matches("[0-9a-f]{64}").doesNotContain(mobile.sessionCredential());
    assertThat(jdbc.queryForObject("select csrf_hash from auth_sessions where id = ?",
        String.class, mobile.principal().sessionId())).isNull();

    var resolvedMobile = service.resolve(mobile.sessionCredential());
    assertThat(resolvedMobile.userId()).isEqualTo(mobile.principal().userId());
    assertThat(resolvedMobile.mobileNumber()).isEqualTo("9876543211");
    assertThat(resolvedMobile.role()).isEqualTo("CITIZEN");
    assertThat(resolvedMobile.sessionId()).isEqualTo(mobile.principal().sessionId());
    assertThat(resolvedMobile.clientType()).isEqualTo(ClientType.MOBILE);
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
    assertThat(jdbc.queryForObject("select last_used_at from auth_sessions where id = ?",
        Instant.class, principal.sessionId())).isEqualTo(NOW.plus(Duration.ofMinutes(29)));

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

  @Test
  void proxiedResolutionReclassifiesALogoutThatOccursBeforeItsSessionTouch() throws Exception {
    var issued = issueMobile("9876543218", "resolve-logout-race");
    var principal = service.resolve(issued.sessionCredential());
    assertThat(org.springframework.aop.support.AopUtils.isAopProxy(service)).isTrue();
    Object target = org.springframework.test.util.AopTestUtils.getTargetObject(service);
    assertThat(org.springframework.test.util.ReflectionTestUtils.getField(target, "sessions"))
        .isSameAs(racedSessions);
    racedSessions.pauseNextCredentialLookup();
    var outcome = new AtomicReference<Throwable>();
    var resolver = new Thread(() -> {
      try {
        service.resolve(issued.sessionCredential());
      } catch (Throwable exception) {
        outcome.set(exception);
      }
    });

    resolver.start();
    assertThat(racedSessions.awaitCredentialLookup()).isTrue();
    service.logout(principal.sessionId());
    racedSessions.releaseCredentialLookup();
    resolver.join(TimeUnit.SECONDS.toMillis(5));

    assertThat(resolver.isAlive()).isFalse();
    assertThat(outcome.get()).isInstanceOfSatisfying(AuthenticationException.class,
        error -> assertThat(error.code()).isEqualTo("SESSION_REVOKED"));
  }

  @Test
  void rejectsACredentialThatDoesNotMatchTheSessionReturnedByAnIndexedLookup() {
    var issued = issueMobile("9876543219", "candidate-mismatch");
    var storedSession = sessions.findByCredentialHash(hasher.hash(issued.sessionCredential())).orElseThrow();
    var candidateService = new AuthenticationService(
        challenges, users, new CandidateSessionRepository(sessions, storedSession), hasher, properties, clock);

    assertAuthenticationError(
        () -> candidateService.resolve("different-but-indexed-candidate"), "AUTHENTICATION_REQUIRED");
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

    @Bean
    @Primary
    PausingSessionRepository pausingSessionRepository(JdbcSessionRepository delegate) {
      return new PausingSessionRepository(delegate);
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

  private static final class PausingSessionRepository implements SessionRepository {
    private final SessionRepository delegate;
    private volatile CountDownLatch credentialLookup;
    private volatile CountDownLatch releaseLookup;

    private PausingSessionRepository(SessionRepository delegate) {
      this.delegate = delegate;
    }

    @Override
    public AuthSession create(AuthSession session) {
      return delegate.create(session);
    }

    @Override
    public Optional<AuthSession> findByCredentialHash(String credentialHash) {
      var session = delegate.findByCredentialHash(credentialHash);
      var lookup = credentialLookup;
      var release = releaseLookup;
      if (lookup == null || release == null) {
        return session;
      }
      lookup.countDown();
      try {
        if (!release.await(5, TimeUnit.SECONDS)) {
          throw new IllegalStateException("Timed out waiting to continue session resolution");
        }
      } catch (InterruptedException exception) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException(exception);
      }
      return session;
    }

    @Override
    public Optional<AuthSession> touch(UUID id, Instant lastUsedAt, Instant idleExpiresAt) {
      return delegate.touch(id, lastUsedAt, idleExpiresAt);
    }

    @Override
    public boolean revoke(UUID id, Instant revokedAt) {
      return delegate.revoke(id, revokedAt);
    }

    private boolean awaitCredentialLookup() throws InterruptedException {
      return credentialLookup.await(5, TimeUnit.SECONDS);
    }

    private void pauseNextCredentialLookup() {
      credentialLookup = new CountDownLatch(1);
      releaseLookup = new CountDownLatch(1);
    }

    private void releaseCredentialLookup() {
      releaseLookup.countDown();
    }
  }

  private static final class CandidateSessionRepository implements SessionRepository {
    private final SessionRepository delegate;
    private final AuthSession candidate;

    private CandidateSessionRepository(SessionRepository delegate, AuthSession candidate) {
      this.delegate = delegate;
      this.candidate = candidate;
    }

    @Override
    public AuthSession create(AuthSession session) {
      return delegate.create(session);
    }

    @Override
    public Optional<AuthSession> findByCredentialHash(String credentialHash) {
      return Optional.of(candidate);
    }

    @Override
    public Optional<AuthSession> touch(UUID id, Instant lastUsedAt, Instant idleExpiresAt) {
      return delegate.touch(id, lastUsedAt, idleExpiresAt);
    }

    @Override
    public boolean revoke(UUID id, Instant revokedAt) {
      return delegate.revoke(id, revokedAt);
    }
  }
}
