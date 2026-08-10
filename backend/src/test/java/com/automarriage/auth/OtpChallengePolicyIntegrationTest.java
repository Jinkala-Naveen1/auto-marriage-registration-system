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
    var service = service(new DevelopmentOtpProvider(hasher, AuthProperties.defaults()));
    for (String mobileNumber : List.of(
        "9876543210", "9876543211", "9876543212", "9876543213", "9876543214")) {
      service.issue(mobileNumber, ClientType.MOBILE, "source-rate-key");
    }

    assertThatThrownBy(() -> service.issue("9876543215", ClientType.MOBILE, "source-rate-key"))
        .isInstanceOfSatisfying(AuthenticationException.class,
            error -> assertThat(error.code()).isEqualTo("AUTH_RATE_LIMITED"));
  }

  @Test
  void resendCooldownAllowsTheExactThirtySecondDatabaseBoundary() {
    service(new DevelopmentOtpProvider(hasher, AuthProperties.defaults()))
        .issue("9876543217", ClientType.WEB, "source-boundary");

    assertThatThrownBy(() -> serviceAt(NOW.plusSeconds(29))
        .issue("9876543217", ClientType.WEB, "source-boundary"))
        .isInstanceOfSatisfying(AuthenticationException.class,
            error -> assertThat(error.code()).isEqualTo("AUTH_RATE_LIMITED"));
    assertThat(serviceAt(NOW.plusSeconds(30))
        .issue("9876543217", ClientType.WEB, "source-boundary").challengeRef()).isNotNull();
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

  private OtpChallengeService service(OtpProvider provider) {
    return serviceAt(NOW, provider, repository);
  }

  private OtpChallengeService service(OtpProvider provider, OtpChallengeRepository challengeRepository) {
    return serviceAt(NOW, provider, challengeRepository);
  }

  private OtpChallengeService serviceAt(Instant instant) {
    return serviceAt(instant, new DevelopmentOtpProvider(hasher, AuthProperties.defaults()), repository);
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

  private static String issueCode(OtpChallengeService service, String mobileNumber, String source) {
    try {
      service.issue(mobileNumber, ClientType.WEB, source);
      return "ISSUED";
    } catch (AuthenticationException exception) {
      return exception.code();
    }
  }

  private static final class CountingOtpProvider implements OtpProvider {
    private final CredentialHasher hasher;
    private final AtomicInteger sentChallengeCount = new AtomicInteger();

    private CountingOtpProvider(CredentialHasher hasher) {
      this.hasher = hasher;
    }

    @Override
    public Delivery send(String mobileNumber, UUID challengeRef) {
      sentChallengeCount.incrementAndGet();
      return new Delivery(
          "barrier-" + challengeRef,
          hasher.hash("test-only-otp-pepper:" + challengeRef + ":123456"));
    }

    @Override
    public boolean verify(String mobileNumber, UUID challengeRef, String suppliedOtp) {
      return "123456".equals(suppliedOtp);
    }

    int sentChallengeCount() {
      return sentChallengeCount.get();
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
    public OtpChallenge consume(UUID id, long expectedVersion, Instant verifiedAt) {
      return delegate.consume(id, expectedVersion, verifiedAt);
    }

    @Override
    public long countCreatedSince(String mobileNumber, Instant since) {
      return delegate.countCreatedSince(mobileNumber, since);
    }
  }
}
