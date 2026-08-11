package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.PostgresIntegrationTest;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class JdbcOtpChallengeRepositoryTest extends PostgresIntegrationTest {
  private static final Instant NOW = Instant.parse("2026-08-10T10:15:30Z");

  @Autowired JdbcOtpChallengeRepository repository;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearChallenges() {
    jdbc.update("delete from otp_challenges");
  }

  @Test
  void createsAndFindsEveryChallengePersistenceField() {
    var challenge = challenge("9876543210", ClientType.WEB, NOW);

    assertThat(repository.find(repository.create(challenge).id())).contains(challenge);
  }

  @Test
  void failureAtMaximumAttemptsLocksChallengeAndAdvancesVersion() {
    var created = repository.create(challenge("9876543211", ClientType.MOBILE, NOW));

    OtpChallenge current = created;
    for (int attempt = 1; attempt <= 5; attempt++) {
      current = repository.recordFailure(current.id(), current.version(), 5, NOW.plusSeconds(attempt));
    }

    assertThat(current.failedAttempts()).isEqualTo(5);
    assertThat(current.state()).isEqualTo("LOCKED");
    assertThat(current.version()).isEqualTo(5L);
  }

  @Test
  void staleFailureVersionDoesNotChangeTheChallenge() {
    var created = repository.create(challenge("9876543212", ClientType.WEB, NOW));
    var failed = repository.recordFailure(created.id(), created.version(), 5, NOW.plusSeconds(1));

    assertThatThrownBy(() -> repository.recordFailure(created.id(), created.version(), 5, NOW.plusSeconds(2)))
        .isInstanceOf(IllegalStateException.class);
    assertThat(repository.find(created.id())).contains(failed);
  }

  @Test
  void consumptionRequiresTheCurrentPendingVersionAndCannotReplay() {
    var created = repository.create(challenge("9876543213", ClientType.MOBILE, NOW));
    var failed = repository.recordFailure(created.id(), created.version(), 5, NOW.plusSeconds(1));

    assertThatThrownBy(() -> repository.consume(created.id(), created.version(), NOW.plusSeconds(10)))
        .isInstanceOf(IllegalStateException.class);
    assertThat(repository.find(created.id())).contains(failed);

    var consumed = repository.consume(created.id(), failed.version(), NOW.plusSeconds(10));
    assertThat(consumed.state()).isEqualTo("VERIFIED");
    assertThat(consumed.verifiedAt()).isEqualTo(NOW.plusSeconds(10));
    assertThat(consumed.version()).isEqualTo(2L);
    assertThatThrownBy(() -> repository.consume(created.id(), failed.version(), NOW.plusSeconds(11)))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void onlyCountsChallengesCreatedOnOrAfterTheRequestedInstant() {
    repository.create(challenge("9876543214", ClientType.WEB, NOW.minusSeconds(1)));
    repository.create(challenge("9876543214", ClientType.WEB, NOW));
    repository.create(challenge("9876543215", ClientType.WEB, NOW));

    assertThat(repository.countCreatedSince("9876543214", NOW)).isEqualTo(1L);
  }

  @Test
  void expiredChallengeRejectsFailureAndConsumptionWithoutChangingState() {
    var expired = repository.create(challenge("9876543216", ClientType.WEB, NOW.minusSeconds(301)));

    assertThatThrownBy(() -> repository.recordFailure(
        expired.id(), expired.version(), 5, NOW)).isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> repository.consume(expired.id(), expired.version(), NOW))
        .isInstanceOf(IllegalStateException.class);
    assertThat(repository.find(expired.id())).contains(expired);
  }

  private static OtpChallenge challenge(String mobileNumber, ClientType clientType, Instant createdAt) {
    return new OtpChallenge(
        UUID.randomUUID(),
        mobileNumber,
        "source-" + mobileNumber,
        clientType,
        "a".repeat(64),
        "provider-ref",
        "PENDING",
        0,
        createdAt,
        createdAt.plusSeconds(300),
        createdAt,
        null,
        0L);
  }
}
