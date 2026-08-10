package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.PostgresIntegrationTest;
import com.automarriage.persistence.JdbcUserRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class JdbcSessionRepositoryTest extends PostgresIntegrationTest {
  private static final Instant NOW = Instant.parse("2026-08-10T10:15:30Z");

  @Autowired JdbcSessionRepository repository;
  @Autowired JdbcUserRepository users;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearSessions() {
    jdbc.update("delete from auth_sessions");
  }

  @Test
  void createsWebSessionAndFindsItByItsCredentialHash() {
    var user = users.findOrCreateCitizen("9876543220");
    var session = session(user.id(), ClientType.WEB, "b".repeat(64), "c".repeat(64));

    assertThat(repository.findByCredentialHash(repository.create(session).credentialHash()))
        .contains(session);
  }

  @Test
  void touchesActiveSessionWithoutExtendingPastAbsoluteExpiry() {
    var user = users.findOrCreateCitizen("9876543221");
    var created = repository.create(session(user.id(), ClientType.MOBILE, "d".repeat(64), null));
    var lastUsed = NOW.plusSeconds(60);
    var idleExpiry = NOW.plusSeconds(300);

    var touched = repository.touch(created.id(), lastUsed, idleExpiry);

    assertThat(touched.lastUsedAt()).isEqualTo(lastUsed);
    assertThat(touched.idleExpiresAt()).isEqualTo(idleExpiry);
    assertThatThrownBy(() -> repository.touch(
        created.id(), NOW.plusSeconds(61), created.absoluteExpiresAt().plusSeconds(1)))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void revocationPreventsSubsequentTouchAndIsNotReportedTwice() {
    var user = users.findOrCreateCitizen("9876543222");
    var created = repository.create(session(user.id(), ClientType.MOBILE, "e".repeat(64), null));

    assertThat(repository.revoke(created.id(), NOW.plusSeconds(1))).isTrue();
    assertThat(repository.revoke(created.id(), NOW.plusSeconds(2))).isFalse();
    assertThatThrownBy(() -> repository.touch(
        created.id(), NOW.plusSeconds(3), NOW.plusSeconds(300)))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void idleExpiredSessionCannotBeTouchedOrHaveItsExpiryExtended() {
    var user = users.findOrCreateCitizen("9876543223");
    var expired = repository.create(new AuthSession(
        UUID.randomUUID(), user.id(), ClientType.MOBILE, "f".repeat(64), null,
        NOW.minusSeconds(600), NOW.minusSeconds(300), NOW.minusSeconds(1), NOW.plusSeconds(600), null));

    assertThatThrownBy(() -> repository.touch(
        expired.id(), NOW, NOW.plusSeconds(300))).isInstanceOf(IllegalStateException.class);
    assertThat(repository.findByCredentialHash(expired.credentialHash())).contains(expired);
  }

  @Test
  void absoluteExpiredSessionCannotBeTouchedWhileItsIdleExpiryIsStillFuture() {
    var user = users.findOrCreateCitizen("9876543224");
    var expired = repository.create(new AuthSession(
        UUID.randomUUID(), user.id(), ClientType.MOBILE, "g".repeat(64), null,
        NOW.minusSeconds(600), NOW.minusSeconds(300), NOW.plusSeconds(300), NOW.minusSeconds(1), null));

    assertThatThrownBy(() -> repository.touch(
        expired.id(), NOW, NOW.plusSeconds(300))).isInstanceOf(IllegalStateException.class);
    assertThat(repository.findByCredentialHash(expired.credentialHash())).contains(expired);
  }

  private static AuthSession session(
      UUID userId, ClientType clientType, String credentialHash, String csrfHash) {
    return new AuthSession(
        UUID.randomUUID(),
        userId,
        clientType,
        credentialHash,
        csrfHash,
        NOW,
        NOW,
        NOW.plusSeconds(300),
        NOW.plusSeconds(600),
        null);
  }
}
