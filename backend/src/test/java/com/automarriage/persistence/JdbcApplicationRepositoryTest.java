package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcUserRepository;
import com.automarriage.persistence.StaleApplicationVersionException;
import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.ApplicationPayload;
import com.automarriage.draft.PartyDraft;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class JdbcApplicationRepositoryTest extends PostgresIntegrationTest {
  @Autowired JdbcApplicationRepository repository;
  @Autowired JdbcUserRepository users;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearApplications() {
    jdbc.update("delete from certificates");
    jdbc.update("delete from application_history");
    jdbc.update("delete from marriage_applications");
    jdbc.execute("alter sequence application_number_seq restart with 1001");
  }

  @Test
  void typedDraftRoundTripsThroughPostgres() {
    var owner = users.findOrCreateCitizen("9876543201");
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var payload = payload("Anita");

    var created = repository.create(owner, payload, now);

    assertThat(created.applicationNumber()).isEqualTo("MAR-1001");
    assertThat(created.ownerId()).isEqualTo(owner.id());
    assertThat(created.status()).isEqualTo("DRAFT");
    assertThat(created.version()).isZero();
    assertThat(created.createdAt()).isEqualTo(now);
    assertThat(created.updatedAt()).isEqualTo(now);
    assertThat(created.payload()).isEqualTo(payload);
    assertThat(created.history()).singleElement().satisfies(item -> {
      assertThat(item).containsEntry("to", "DRAFT");
      assertThat(item).containsEntry("comment", "Draft created");
    });
    assertThat(repository.findById(created.id())).contains(created);
  }

  @Test
  void prototypeJsonIsReadWithoutDiscardingLegacyValues() {
    var owner = users.findOrCreateCitizen("9876543299");
    var id = UUID.randomUUID();
    var now = Instant.parse("2026-08-09T10:15:30Z");
    jdbc.update(
        "insert into marriage_applications (id, application_number, owner_id, status, payload, version, created_at, updated_at) values (?, ?, ?, 'DRAFT', cast(? as jsonb), 0, ?, ?)",
        id, "MAR-1999", owner.id(), "{\"brideName\":\"Sita\",\"documentTypes\":[\"BRIDE_ID\"]}",
        java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));

    var payload = repository.findById(id).orElseThrow().payload();

    assertThat(payload.draft().bride().legalName()).isEqualTo("Sita");
    assertThat(payload.retainedLegacy()).containsKey("documentTypes");
  }

  @Test
  void ownerQueriesAreIsolatedAndRegistrarQueueExcludesDrafts() {
    var firstOwner = users.findOrCreateCitizen("9876543202");
    var secondOwner = users.findOrCreateCitizen("9876543203");
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var first = repository.create(firstOwner, payload("Anita"), now);
    var second = repository.create(secondOwner, payload("Beena"), now.plusSeconds(1));

    var submitted = repository.transition(
        first.id(), first.version(), "DRAFT", "SUBMITTED", "Submitted by citizen", firstOwner,
        now.plusSeconds(2));

    assertThat(repository.findByOwner(firstOwner.id())).containsExactly(submitted);
    assertThat(repository.findByOwner(secondOwner.id())).containsExactly(second);
    assertThat(repository.findRegistrarQueue()).containsExactly(submitted);
  }

  @Test
  void transitionChangesStatusAndAppendsHistoryInOneTransaction() {
    var owner = users.findOrCreateCitizen("9876543204");
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var created = repository.create(owner, payload("Anita"), now);

    var transitioned = repository.transition(
        created.id(), created.version(), "DRAFT", "SUBMITTED", "Submitted by citizen", owner,
        now.plusSeconds(1));

    assertThat(transitioned.status()).isEqualTo("SUBMITTED");
    assertThat(transitioned.version()).isEqualTo(1);
    assertThat(transitioned.updatedAt()).isEqualTo(now.plusSeconds(1));
    assertThat(transitioned.history()).hasSize(2);
    assertThat(transitioned.history().get(1)).containsExactly(
        Map.entry("from", "DRAFT"),
        Map.entry("to", "SUBMITTED"),
        Map.entry("comment", "Submitted by citizen"),
        Map.entry("actorRole", "CITIZEN"),
        Map.entry("at", now.plusSeconds(1).toString()));

    assertThatThrownBy(() -> repository.transition(
        transitioned.id(), transitioned.version(), "SUBMITTED", "APPROVED", null, owner,
        now.plusSeconds(2)))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(repository.findById(created.id()).orElseThrow()).isEqualTo(transitioned);
  }

  @Test
  void transitionRequiresTheExpectedSourceStateInSql() {
    var owner = users.findOrCreateCitizen("9876543291");
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var created = repository.create(owner, payload("Anita"), now);

    assertThatThrownBy(() -> repository.transition(
        created.id(), created.version(), "CORRECTION_REQUESTED", "SUBMITTED",
        "Incorrect expected state", owner, now.plusSeconds(1)))
        .isInstanceOf(StaleApplicationVersionException.class);

    var unchanged = repository.findById(created.id()).orElseThrow();
    assertThat(unchanged.status()).isEqualTo("DRAFT");
    assertThat(unchanged.version()).isZero();
    assertThat(unchanged.history()).hasSize(1);
  }

  @Test
  void updatePayloadRejectsAStaleVersion() {
    var owner = users.findOrCreateCitizen("9876543205");
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var created = repository.create(owner, payload("Anita"), now);

    repository.updatePayload(
        created.id(), created.version(), payload("Anita Rao"), now.plusSeconds(1));

    assertThatThrownBy(() -> repository.updatePayload(
        created.id(), created.version(), payload("Stale"), now.plusSeconds(2)))
        .isInstanceOf(StaleApplicationVersionException.class);
  }

  @Test
  void updatePayloadRejectsMatchingVersionAfterApplicationIsSubmitted() {
    var owner = users.findOrCreateCitizen("9876543206");
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var created = repository.create(owner, payload("Winning Bride"), now);
    var submitted = repository.transition(
        created.id(),
        created.version(),
        "DRAFT",
        "SUBMITTED",
        "Submitted by citizen",
        owner,
        now.plusSeconds(1));

    assertThatThrownBy(() -> repository.updatePayload(
        submitted.id(),
        submitted.version(),
        payload("Future overwrite"),
        now.plusSeconds(2)))
        .isInstanceOf(StaleApplicationVersionException.class);

    assertThat(repository.findById(created.id()).orElseThrow())
        .satisfies(reloaded -> {
          assertThat(reloaded.status()).isEqualTo("SUBMITTED");
          assertThat(reloaded.payload().draft().bride().legalName()).isEqualTo("Winning Bride");
          assertThat(reloaded.version()).isEqualTo(submitted.version());
        });
  }

  private static ApplicationPayload payload(String brideName) {
    return new ApplicationPayload(
        new ApplicationDraft(1, null, new PartyDraft(brideName, null, null, null, null),
            null, null, null, null),
        Map.<String, JsonNode>of());
  }
}
