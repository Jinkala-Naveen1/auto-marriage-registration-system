package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcUserRepository;
import com.automarriage.persistence.StaleApplicationVersionException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
  void createAssignsNumberAndRoundTripsOnlyCitizenPayloadWithDraftHistory() {
    var owner = users.findOrCreateCitizen("9876543201");
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var payload = new LinkedHashMap<String, Object>();
    payload.put("brideName", "Anita");
    payload.put("witnesses", List.of(Map.of("name", "Witness One")));
    payload.put("id", "citizen-must-not-control-this");
    payload.put("status", "APPROVED");
    payload.put("version", 99);

    var created = repository.create(owner, payload, now);

    assertThat(created.applicationNumber()).isEqualTo("MAR-1001");
    assertThat(created.ownerId()).isEqualTo(owner.id());
    assertThat(created.status()).isEqualTo("DRAFT");
    assertThat(created.version()).isZero();
    assertThat(created.createdAt()).isEqualTo(now);
    assertThat(created.updatedAt()).isEqualTo(now);
    assertThat(created.payload()).containsExactlyInAnyOrderEntriesOf(Map.of(
        "brideName", "Anita",
        "witnesses", List.of(Map.of("name", "Witness One"))));
    var draftHistory = new LinkedHashMap<String, Object>();
    draftHistory.put("from", null);
    draftHistory.put("to", "DRAFT");
    draftHistory.put("comment", "Draft created");
    draftHistory.put("actorRole", "CITIZEN");
    draftHistory.put("at", now.toString());
    assertThat(created.history()).containsExactly(draftHistory);
    assertThat(repository.findById(created.id())).contains(created);
  }

  @Test
  void ownerQueriesAreIsolatedAndRegistrarQueueExcludesDrafts() {
    var firstOwner = users.findOrCreateCitizen("9876543202");
    var secondOwner = users.findOrCreateCitizen("9876543203");
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var first = repository.create(firstOwner, Map.of("brideName", "Anita"), now);
    var second = repository.create(secondOwner, Map.of("brideName", "Beena"), now.plusSeconds(1));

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
    var created = repository.create(owner, Map.of("brideName", "Anita"), now);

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
  void updatePayloadRejectsAStaleVersion() {
    var owner = users.findOrCreateCitizen("9876543205");
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var created = repository.create(owner, Map.of("brideName", "Anita"), now);

    repository.updatePayload(
        created.id(), created.version(), Map.of("brideName", "Anita Rao"), now.plusSeconds(1));

    assertThatThrownBy(() -> repository.updatePayload(
        created.id(), created.version(), Map.of("brideName", "Stale"), now.plusSeconds(2)))
        .isInstanceOf(StaleApplicationVersionException.class);
  }

  @Test
  void updatePayloadRejectsMatchingVersionAfterApplicationIsSubmitted() {
    var owner = users.findOrCreateCitizen("9876543206");
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var created = repository.create(owner, Map.of("brideName", "Winning Bride"), now);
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
        Map.of("brideName", "Future overwrite"),
        now.plusSeconds(2)))
        .isInstanceOf(StaleApplicationVersionException.class);

    assertThat(repository.findById(created.id()).orElseThrow())
        .satisfies(reloaded -> {
          assertThat(reloaded.status()).isEqualTo("SUBMITTED");
          assertThat(reloaded.payload()).containsEntry("brideName", "Winning Bride");
          assertThat(reloaded.version()).isEqualTo(submitted.version());
        });
  }
}
