package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.PostgresIntegrationTest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class OtpChallengePolicyIntegrationTest extends PostgresIntegrationTest {
  private static final Instant NOW = Instant.parse("2026-08-10T10:15:30Z");

  @Autowired JdbcOtpChallengeRepository repository;
  @Autowired CredentialHasher hasher;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearChallenges() {
    jdbc.update("delete from otp_challenges");
  }

  @Test
  void databaseRateLimitAppliesAcrossMobileNumbersForTheSameRequestSource() {
    var service = service(new DevelopmentOtpProvider());
    for (String mobileNumber : List.of(
        "9876543210", "9876543211", "9876543212", "9876543213", "9876543214")) {
      service.issue(mobileNumber, ClientType.MOBILE, source("source-rate-key"));
    }

    assertThatThrownBy(() -> service.issue("9876543215", ClientType.MOBILE, source("source-rate-key")))
        .isInstanceOfSatisfying(AuthenticationException.class,
            error -> assertThat(error.code()).isEqualTo("AUTH_RATE_LIMITED"));
  }

  @Test
  void resendCooldownAllowsTheExactThirtySecondDatabaseBoundary() {
    service(new DevelopmentOtpProvider())
        .issue("9876543217", ClientType.WEB, source("source-boundary"));

    assertThatThrownBy(() -> serviceAt(NOW.plusSeconds(29))
        .issue("9876543217", ClientType.WEB, source("source-boundary")))
        .isInstanceOfSatisfying(AuthenticationException.class,
            error -> assertThat(error.code()).isEqualTo("AUTH_RATE_LIMITED"));
    assertThat(serviceAt(NOW.plusSeconds(30))
        .issue("9876543217", ClientType.WEB, source("source-boundary")).challengeRef()).isNotNull();
  }

  @Test
  void concurrentRequestsCreateOnlyOneChallengeForTheSameMobileNumber() throws Exception {
    var provider = new CountingOtpProvider(hasher);
    var guardedRepository = new BarrierChallengeRepository(repository, 2);
    try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
      var requests = List.<Callable<String>>of(
          () -> issueCode(service(provider, guardedRepository), "9876543216", "source-concurrent"),
          () -> issueCode(service(provider, guardedRepository), "9876543216", "source-concurrent"));

      var results = executor.invokeAll(requests).stream().map(result -> {
        try {
          return result.get();
        } catch (Exception exception) {
          throw new AssertionError(exception);
        }
      }).toList();

      assertThat(results).containsExactlyInAnyOrder("ISSUED", "AUTH_RATE_LIMITED");
      assertThat(jdbc.queryForObject(
          "select count(*) from otp_challenges where mobile_number = '9876543216'", Integer.class))
          .isEqualTo(1);
      assertThat(provider.sentChallengeCount()).isEqualTo(1);
    }
  }

  @Test
  void concurrentRequestsFromOneSourceRespectTheSharedSourceRatePolicy() throws Exception {
    var provider = new CountingOtpProvider(hasher);
    var guardedRepository = new BarrierChallengeRepository(repository, 6);
    try (ExecutorService executor = Executors.newFixedThreadPool(6)) {
      var requests = List.<Callable<String>>of(
          () -> issueCode(service(provider, guardedRepository), "9876543220", "shared-source"),
          () -> issueCode(service(provider, guardedRepository), "9876543221", "shared-source"),
          () -> issueCode(service(provider, guardedRepository), "9876543222", "shared-source"),
          () -> issueCode(service(provider, guardedRepository), "9876543223", "shared-source"),
          () -> issueCode(service(provider, guardedRepository), "9876543224", "shared-source"),
          () -> issueCode(service(provider, guardedRepository), "9876543225", "shared-source"));

      var results = executor.invokeAll(requests).stream().map(result -> {
        try {
          return result.get();
        } catch (Exception exception) {
          throw new AssertionError(exception);
        }
      }).toList();

      assertThat(results).containsExactlyInAnyOrder(
          "ISSUED", "ISSUED", "ISSUED", "ISSUED", "ISSUED", "AUTH_RATE_LIMITED");
      assertThat(jdbc.queryForObject(
          "select count(*) from otp_challenges where request_source_key = ?",
          Integer.class, source("shared-source").value())).isEqualTo(5);
      assertThat(provider.sentChallengeCount()).isEqualTo(5);
    }
  }

  @Test
  void concurrentInvalidAttemptsAllCountUntilTheChallengeLocks() throws Exception {
    var service = service(new BarrierInvalidOtpProvider(hasher, 5));
    var challenge = service.issue("9876543218", ClientType.WEB, source("source-invalid-concurrent"));
    try (ExecutorService executor = Executors.newFixedThreadPool(5)) {
      var results = executor.invokeAll(List.<Callable<String>>of(
          () -> verifyCode(service, challenge.challengeRef()),
          () -> verifyCode(service, challenge.challengeRef()),
          () -> verifyCode(service, challenge.challengeRef()),
          () -> verifyCode(service, challenge.challengeRef()),
          () -> verifyCode(service, challenge.challengeRef())))
          .stream().map(result -> {
            try {
              return result.get();
            } catch (Exception exception) {
              throw new AssertionError(exception);
            }
          }).toList();

      assertThat(results).containsExactlyInAnyOrder(
          "INVALID_OTP", "INVALID_OTP", "INVALID_OTP", "INVALID_OTP", "OTP_ATTEMPTS_EXCEEDED");
      assertThat(repository.find(challenge.challengeRef()).orElseThrow())
          .extracting(OtpChallenge::failedAttempts, OtpChallenge::state)
          .containsExactly(5, "LOCKED");
    }
  }

  private OtpChallengeService service(OtpProvider provider) {
    return serviceAt(NOW, provider, repository);
  }

  private OtpChallengeService service(OtpProvider provider, OtpChallengeRepository challengeRepository) {
    return serviceAt(NOW, provider, challengeRepository);
  }

  private OtpChallengeService serviceAt(Instant instant) {
    return serviceAt(instant, new DevelopmentOtpProvider(), repository);
  }

  private OtpChallengeService serviceAt(Instant instant, OtpProvider provider) {
    return serviceAt(instant, provider, repository);
  }

  private OtpChallengeService serviceAt(
      Instant instant, OtpProvider provider, OtpChallengeRepository challengeRepository) {
    return new OtpChallengeService(
        challengeRepository,
        provider,
        AuthProperties.defaults(),
        hasher,
        Clock.fixed(instant, ZoneOffset.UTC));
  }

  private String issueCode(OtpChallengeService service, String mobileNumber, String source) {
    try {
      service.issue(mobileNumber, ClientType.WEB, source(source));
      return "ISSUED";
    } catch (AuthenticationException exception) {
      return exception.code();
    }
  }

  private static String verifyCode(OtpChallengeService service, UUID challengeRef) {
    try {
      service.verify(challengeRef, "111111");
      return "VERIFIED";
    } catch (AuthenticationException exception) {
      return exception.code();
    }
  }

  private RequestSourceKey source(String rawSource) {
    return RequestSourceKey.fromTrustedInput(rawSource, hasher, AuthProperties.defaults());
  }

  private static final class CountingOtpProvider implements OtpProvider {
    private final CredentialHasher hasher;
    private final AtomicInteger sentChallengeCount = new AtomicInteger();

    private CountingOtpProvider(CredentialHasher hasher) {
      this.hasher = hasher;
    }

    @Override
    public Delivery send(String mobileNumber, UUID challengeRef, OtpVerifier verifier) {
      sentChallengeCount.incrementAndGet();
      return new Delivery(
          ProviderReference.fromProvider("barrier-" + challengeRef), verifier.hash("123456"));
    }

    @Override
    public boolean verify(String mobileNumber, UUID challengeRef, ProviderReference providerReference, String suppliedOtp) {
      return "123456".equals(suppliedOtp);
    }

    int sentChallengeCount() {
      return sentChallengeCount.get();
    }
  }

  private static final class BarrierInvalidOtpProvider implements OtpProvider {
    private final CredentialHasher hasher;
    private final CyclicBarrier verificationBarrier;

    private BarrierInvalidOtpProvider(CredentialHasher hasher, int parties) {
      this.hasher = hasher;
      verificationBarrier = new CyclicBarrier(parties);
    }

    @Override
    public Delivery send(String mobileNumber, UUID challengeRef, OtpVerifier verifier) {
      return new Delivery(
          ProviderReference.fromProvider("invalid-" + challengeRef), verifier.hash("123456"));
    }

    @Override
    public boolean verify(String mobileNumber, UUID challengeRef, ProviderReference providerReference, String suppliedOtp) {
      try {
        verificationBarrier.await();
      } catch (Exception exception) {
        throw new IllegalStateException(exception);
      }
      return false;
    }
  }

  private static final class BarrierChallengeRepository implements OtpChallengeRepository {
    private final OtpChallengeRepository delegate;
    private final CyclicBarrier barrier;

    private BarrierChallengeRepository(OtpChallengeRepository delegate, int parties) {
      this.delegate = delegate;
      barrier = new CyclicBarrier(parties);
    }

    @Override
    public OtpChallenge create(OtpChallenge challenge) {
      return delegate.create(challenge);
    }

    @Override
    public Optional<OtpChallenge> createIfAllowed(
        String mobileNumber,
        String requestSourceKey,
        Instant cooldownExclusiveBoundary,
        Instant rateLimitExclusiveBoundary,
        int maximumChallenges,
        java.util.function.Supplier<OtpChallenge> challengeFactory) {
      try {
        barrier.await();
      } catch (Exception exception) {
        throw new IllegalStateException(exception);
      }
      return delegate.createIfAllowed(
          mobileNumber,
          requestSourceKey,
          cooldownExclusiveBoundary,
          rateLimitExclusiveBoundary,
          maximumChallenges,
          challengeFactory);
    }

    @Override
    public Optional<OtpChallenge> find(UUID id) {
      return delegate.find(id);
    }

    @Override
    public OtpChallenge recordFailure(UUID id, long expectedVersion, int maximumAttempts, Instant at) {
      return delegate.recordFailure(id, expectedVersion, maximumAttempts, at);
    }

    @Override
    public OtpChallenge recordFailureAtomically(UUID id, int maximumAttempts, Instant at) {
      return delegate.recordFailureAtomically(id, maximumAttempts, at);
    }

    @Override
    public OtpChallenge consume(UUID id, long expectedVersion, Instant verifiedAt) {
      return delegate.consume(id, expectedVersion, verifiedAt);
    }

    @Override
    public long countCreatedSince(String mobileNumber, Instant since) {
      return delegate.countCreatedSince(mobileNumber, since);
    }
  }
}
