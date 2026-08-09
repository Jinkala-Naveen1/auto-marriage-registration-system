package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.ApplicationPayload;
import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcIdempotencyRepository;
import com.automarriage.persistence.JdbcUserRepository;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class JdbcIdempotencyRepositoryTest extends PostgresIntegrationTest {
  @Autowired JdbcIdempotencyRepository repository;
  @Autowired JdbcApplicationRepository applications;
  @Autowired JdbcUserRepository users;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearData() {
    jdbc.update("delete from operation_idempotency");
    jdbc.update("delete from application_history");
    jdbc.update("delete from marriage_applications");
  }

  @Test
  void reserveAndCompleteRoundTripCanonicalResponse() {
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var actor = users.findOrCreateCitizen("9876543281");
    var application = applications.create(actor, new ApplicationPayload(ApplicationDraft.empty(), Map.of()), now);
    var fingerprint = "a".repeat(64);

    var reserved = repository.reserve(actor.id(), "SUBMIT_APPLICATION", "submit-key-001",
        fingerprint, application.id(), now);
    assertThat(reserved.state()).isEqualTo("PENDING");

    var completed = repository.complete(actor.id(), "SUBMIT_APPLICATION", "submit-key-001",
        application.id(), 1L, "{\"status\":\"SUBMITTED\"}", now.plusSeconds(1));
    assertThat(repository.find(actor.id(), "SUBMIT_APPLICATION", "submit-key-001"))
        .contains(completed);
  }

  @Test
  void aKeyCannotBeReservedTwice() {
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var actor = users.findOrCreateCitizen("9876543282");
    var application = applications.create(actor, new ApplicationPayload(ApplicationDraft.empty(), Map.of()), now);
    repository.reserve(actor.id(), "SUBMIT_APPLICATION", "submit-key-002", "b".repeat(64),
        application.id(), now);

    assertThatThrownBy(() -> repository.reserve(actor.id(), "SUBMIT_APPLICATION",
        "submit-key-002", "b".repeat(64), application.id(), now))
        .isInstanceOf(DuplicateKeyException.class);
  }
}
