package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OtpChallengeServiceTest {
  private static final Instant NOW = Instant.parse("2026-08-10T10:15:30Z");

  private final InMemoryChallengeRepository repository = new InMemoryChallengeRepository();
  private final TestOtpProvider provider = new TestOtpProvider();
  private final MutableClock clock = new MutableClock(NOW);
  private OtpChallengeService service;

  @BeforeEach
  void setUp() {
    service = new OtpChallengeService(
        repository, provider, AuthProperties.defaults(), new CredentialHasher(), clock);
  }

  @Test
  void challengeIsMaskedHasFiveMinuteExpiryAndStoresOnlyTheOtpHash() {
    var response = service.issue("9876543210", ClientType.WEB, source("source-a"));

    assertThat(response.maskedDestination()).isEqualTo("******3210");
    assertThat(response.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(5)));
    assertThat(repository.find(response.challengeRef()).orElseThrow().otpHash())
        .matches("[0-9a-f]{64}").doesNotContain("123456");
  }

  @Test
  void normalizesTheMobileNumberBeforeCreatingAndSendingTheChallenge() {
    var response = service.issue("+91 98765-43210", ClientType.MOBILE, source("source-a"));

    assertThat(repository.find(response.challengeRef()).orElseThrow().mobileNumber())
        .isEqualTo("9876543210");
    assertThat(provider.sentMobileNumbers()).containsExactly("9876543210");
  }

  @Test
  void derivesAStableOpaqueRequestSourceKeyBeforePersistence() {
    String rawSource = "203.0.113.24";
    var first = source(rawSource);
    var second = source(rawSource);

    var response = service.issue("9876543220", ClientType.WEB, first);

    assertThat(first).isEqualTo(second);
    assertThat(first.value()).doesNotContain(rawSource).matches("[0-9a-f]{64}");
    assertThat(repository.find(response.challengeRef()).orElseThrow().requestSourceKey())
        .isEqualTo(first.value()).doesNotContain(rawSource);
  }

  @Test
  void requestSourceKeyCanOnlyBeConstructedThroughItsTrustedFactory() {
    assertThat(RequestSourceKey.class.getDeclaredConstructors())
        .allMatch(constructor -> Modifier.isPrivate(constructor.getModifiers()));
  }

  @Test
  void providerReferenceRejectsRawOtpValues() {
    assertThatThrownBy(() -> ProviderReference.fromProvider("123456"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void fifthInvalidAttemptLocksChallenge() {
    var challenge = service.issue("9876543211", ClientType.MOBILE, source("source-b"));

    for (int attempt = 1; attempt < 5; attempt++) {
      assertAuthenticationError(
          () -> service.verify(challenge.challengeRef(), "111111"), "INVALID_OTP");
    }

    assertAuthenticationError(
        () -> service.verify(challenge.challengeRef(), "111111"), "OTP_ATTEMPTS_EXCEEDED");
    assertThat(repository.find(challenge.challengeRef()).orElseThrow().state()).isEqualTo("LOCKED");
  }

  @Test
  void successfulChallengeReturnsNormalizedIdentityAndCannotBeReplayed() {
    var challenge = service.issue("9876543212", ClientType.WEB, source("source-c"));

    assertThat(service.verify(challenge.challengeRef(), "123456"))
        .isEqualTo(new VerifiedChallenge("9876543212", ClientType.WEB));
    assertAuthenticationError(
        () -> service.verify(challenge.challengeRef(), "123456"), "INVALID_OTP");
    assertThat(repository.find(challenge.challengeRef()).orElseThrow().state()).isEqualTo("VERIFIED");
  }

  @Test
  void acceptsTheOtpVerifiedByAReplacementProvider() {
    service = new OtpChallengeService(
        repository, new ReplacementOtpProvider(), AuthProperties.defaults(), new CredentialHasher(), clock);
    var challenge = service.issue("9876543218", ClientType.MOBILE, source("source-replacement"));

    assertThat(service.verify(challenge.challengeRef(), "654321"))
        .isEqualTo(new VerifiedChallenge("9876543218", ClientType.MOBILE));
  }

  @Test
  void externalProviderCanIssueAndLaterVerifyItsOwnChallenge() {
    service = new OtpChallengeService(
        repository, new OpaqueExternalProvider(), AuthProperties.defaults(), new CredentialHasher(), clock);
    var challenge = service.issue("9876543219", ClientType.MOBILE, source("source-external"));

    assertThat(service.verify(challenge.challengeRef(), "654321"))
        .isEqualTo(new VerifiedChallenge("9876543219", ClientType.MOBILE));
  }

  @Test
  void developmentProviderHashesTheOtpWithServerOnlyPepper() {
    var hasher = new CredentialHasher();
    var challengeRef = UUID.randomUUID();

    assertThat(new DevelopmentOtpProvider().send(
        "9876543210", challengeRef, otp -> hasher.hash("server-pepper:" + challengeRef + ":" + otp))
        .otpHash()).matches("[0-9a-f]{64}").doesNotContain("123456");
  }

  @Test
  void challengeExpiresAtTheExactExpiryBoundary() {
    var challenge = service.issue("9876543213", ClientType.MOBILE, source("source-d"));
    clock.set(NOW.plus(Duration.ofMinutes(5)));

    assertAuthenticationError(
        () -> service.verify(challenge.challengeRef(), "123456"), "OTP_CHALLENGE_EXPIRED");
  }

  @Test
  void resendCooldownExpiresAtTheExactThirtySecondBoundary() {
    service.issue("9876543214", ClientType.MOBILE, source("source-e"));
    clock.set(NOW.plusSeconds(29));

    assertAuthenticationError(
        () -> service.issue("9876543214", ClientType.MOBILE, source("source-e")), "AUTH_RATE_LIMITED");

    clock.set(NOW.plusSeconds(30));
    assertThat(service.issue("9876543214", ClientType.MOBILE, source("source-e")).challengeRef())
        .isNotNull();
  }

  @Test
  void databaseBackedRateLimitRejectsASixthChallengeInsideTheChallengeWindow() {
    for (int attempt = 0; attempt < 5; attempt++) {
      repository.create(challenge("9876543215", NOW.minusSeconds(60 + attempt)));
    }

    assertAuthenticationError(
        () -> service.issue("9876543215", ClientType.WEB, source("source-f")), "AUTH_RATE_LIMITED");
  }

  @Test
  void rateLimitedResponsesDoNotRevealWhichMobileNumberExists() {
    for (String mobileNumber : List.of("9876543216", "9876543217")) {
      for (int attempt = 0; attempt < 5; attempt++) {
        repository.create(challenge(mobileNumber, NOW.minusSeconds(60 + attempt)));
      }
    }

    var first = authenticationException(
        () -> service.issue("9876543216", ClientType.WEB, source("source-g")));
    var second = authenticationException(
        () -> service.issue("9876543217", ClientType.WEB, source("source-g")));

    assertThat(first.code()).isEqualTo(second.code()).isEqualTo("AUTH_RATE_LIMITED");
    assertThat(first.getMessage()).isEqualTo(second.getMessage());
  }

  private static void assertAuthenticationError(ThrowingRunnable action, String code) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(AuthenticationException.class,
            error -> assertThat(error.code()).isEqualTo(code));
  }

  private static AuthenticationException authenticationException(ThrowingRunnable action) {
    return assertThrows(AuthenticationException.class, action::run);
  }

  private static RequestSourceKey source(String rawSource) {
    return RequestSourceKey.fromTrustedInput(rawSource, new CredentialHasher(), AuthProperties.defaults());
  }

  private static OtpChallenge challenge(String mobileNumber, Instant createdAt) {
    return new OtpChallenge(
        UUID.randomUUID(), mobileNumber, "source-" + mobileNumber, ClientType.MOBILE, "a".repeat(64),
        "provider-ref", "PENDING", 0,
        createdAt, createdAt.plus(Duration.ofMinutes(5)), createdAt, null, 0L);
  }

  @FunctionalInterface
  private interface ThrowingRunnable {
    void run();
  }

  private static final class MutableClock extends Clock {
    private Instant current;

    private MutableClock(Instant current) {
      this.current = current;
    }

    void set(Instant instant) {
      current = instant;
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
      return current;
    }
  }

  private static final class TestOtpProvider implements OtpProvider {
    private final List<String> sentMobileNumbers = new ArrayList<>();
    @Override
    public Delivery send(String mobileNumber, UUID challengeRef, OtpVerifier verifier) {
      sentMobileNumbers.add(mobileNumber);
      return new Delivery(ProviderReference.fromProvider("provider-" + challengeRef), verifier.hash("123456"));
    }

    @Override
    public boolean verify(String mobileNumber, UUID challengeRef, ProviderReference providerReference, String suppliedOtp) {
      return "123456".equals(suppliedOtp);
    }

    List<String> sentMobileNumbers() {
      return sentMobileNumbers;
    }
  }

  private static final class ReplacementOtpProvider implements OtpProvider {
    @Override
    public Delivery send(String mobileNumber, UUID challengeRef, OtpVerifier verifier) {
      return new Delivery(ProviderReference.fromProvider("replacement-" + challengeRef), verifier.hash("654321"));
    }

    @Override
    public boolean verify(String mobileNumber, UUID challengeRef, ProviderReference providerReference, String suppliedOtp) {
      return "654321".equals(suppliedOtp);
    }
  }

  private static final class OpaqueExternalProvider implements OtpProvider {
    @Override
    public Delivery send(String mobileNumber, UUID challengeRef, OtpVerifier verifier) {
      return new Delivery(ProviderReference.fromProvider("external-" + challengeRef), verifier.hash("654321"));
    }

    @Override
    public boolean verify(String mobileNumber, UUID challengeRef, ProviderReference providerReference, String suppliedOtp) {
      return "654321".equals(suppliedOtp);
    }
  }

  private static final class InMemoryChallengeRepository implements OtpChallengeRepository {
    private final Map<UUID, OtpChallenge> challenges = new HashMap<>();

    @Override
    public OtpChallenge create(OtpChallenge challenge) {
      challenges.put(challenge.id(), challenge);
      return challenge;
    }

    @Override
    public Optional<OtpChallenge> createIfAllowed(
        String mobileNumber,
        String requestSourceKey,
        Instant cooldownExclusiveBoundary,
        Instant rateLimitExclusiveBoundary,
        int maximumChallenges,
        java.util.function.Supplier<OtpChallenge> challengeFactory) {
      if (countCreatedAfterMobile(mobileNumber, cooldownExclusiveBoundary) > 0
          || countCreatedAfterMobile(mobileNumber, rateLimitExclusiveBoundary)
              >= maximumChallenges
          || countCreatedAfterSource(requestSourceKey, rateLimitExclusiveBoundary)
              >= maximumChallenges) {
        return Optional.empty();
      }
      return Optional.of(create(challengeFactory.get()));
    }

    @Override
    public Optional<OtpChallenge> find(UUID id) {
      return Optional.ofNullable(challenges.get(id));
    }

    @Override
    public OtpChallenge recordFailure(UUID id, long expectedVersion, int maximumAttempts, Instant at) {
      var challenge = requirePending(id, expectedVersion, at);
      int failedAttempts = challenge.failedAttempts() + 1;
      var updated = new OtpChallenge(
          challenge.id(), challenge.mobileNumber(), challenge.requestSourceKey(), challenge.clientType(),
          challenge.otpHash(),
          challenge.providerReference(), failedAttempts >= maximumAttempts ? "LOCKED" : "PENDING",
          failedAttempts, challenge.createdAt(), challenge.expiresAt(), challenge.lastSentAt(),
          challenge.verifiedAt(), challenge.version() + 1);
      challenges.put(id, updated);
      return updated;
    }

    @Override
    public OtpChallenge recordFailureAtomically(UUID id, int maximumAttempts, Instant at) {
      var challenge = requirePending(id, find(id).orElseThrow().version(), at);
      return recordFailure(id, challenge.version(), maximumAttempts, at);
    }

    @Override
    public OtpChallenge consume(UUID id, long expectedVersion, Instant verifiedAt) {
      var challenge = requirePending(id, expectedVersion, verifiedAt);
      var updated = new OtpChallenge(
          challenge.id(), challenge.mobileNumber(), challenge.requestSourceKey(), challenge.clientType(),
          challenge.otpHash(),
          challenge.providerReference(), "VERIFIED", challenge.failedAttempts(), challenge.createdAt(),
          challenge.expiresAt(), challenge.lastSentAt(), verifiedAt, challenge.version() + 1);
      challenges.put(id, updated);
      return updated;
    }

    @Override
    public long countCreatedSince(String mobileNumber, Instant since) {
      return challenges.values().stream()
          .filter(challenge -> challenge.mobileNumber().equals(mobileNumber))
          .filter(challenge -> !challenge.createdAt().isBefore(since))
          .count();
    }

    private long countCreatedAfterMobile(String mobileNumber, Instant boundary) {
      return challenges.values().stream()
          .filter(challenge -> challenge.mobileNumber().equals(mobileNumber))
          .filter(challenge -> challenge.createdAt().isAfter(boundary))
          .count();
    }

    private long countCreatedAfterSource(String requestSourceKey, Instant boundary) {
      return challenges.values().stream()
          .filter(challenge -> challenge.requestSourceKey().equals(requestSourceKey))
          .filter(challenge -> challenge.createdAt().isAfter(boundary))
          .count();
    }

    private OtpChallenge requirePending(UUID id, long expectedVersion, Instant at) {
      var challenge = find(id).orElseThrow();
      if (!challenge.state().equals("PENDING") || challenge.version() != expectedVersion
          || !challenge.expiresAt().isAfter(at)) {
        throw new IllegalStateException("challenge no longer pending");
      }
      return challenge;
    }
  }
}
