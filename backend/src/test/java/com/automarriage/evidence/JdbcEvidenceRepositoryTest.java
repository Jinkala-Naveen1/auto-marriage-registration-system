package com.automarriage.evidence;

import static com.automarriage.evidence.EvidenceStatus.ACCEPTED;
import static com.automarriage.evidence.EvidenceStatus.CORRECTION_REQUIRED;
import static com.automarriage.evidence.EvidenceStatus.PROVIDED;
import static com.automarriage.evidence.EvidenceType.BRIDE_IDENTITY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.PostgresIntegrationTest;
import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcEvidenceRepository;
import com.automarriage.persistence.JdbcUserRepository;
import java.sql.Connection;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class JdbcEvidenceRepositoryTest extends PostgresIntegrationTest {
  private static final Instant NOW = Instant.parse("2026-08-11T00:00:00Z");

  @Autowired JdbcEvidenceRepository repository;
  @Autowired JdbcApplicationRepository applications;
  @Autowired JdbcUserRepository users;
  @Autowired JdbcTemplate jdbc;
  @Autowired DataSource dataSource;

  private java.util.UUID applicationId;

  @BeforeEach
  void setUpApplication() {
    jdbc.update("delete from certificates");
    jdbc.update("delete from marriage_applications");
    var citizen = users.findOrCreateCitizen("9876543251");
    applicationId = applications.create(citizen, TestDrafts.payload("Anita"), NOW).id();
  }

  @Test
  void citizenProvidesAndReplacesEvidenceWithOptimisticVersion() {
    var created = repository.provide(applicationId, BRIDE_IDENTITY,
        "bride-id.pdf", "demo-ref-1", 0, NOW);

    assertThat(created.version()).isEqualTo(1);
    assertThat(created.status()).isEqualTo(PROVIDED);
    assertThat(created.registrarNote()).isNull();
    assertThatThrownBy(() -> repository.provide(applicationId, BRIDE_IDENTITY,
        "duplicate-first-provide.pdf", "demo-ref-zero", 0, NOW.plusSeconds(1)))
        .isInstanceOf(StaleEvidenceVersionException.class);

    var replaced = repository.provide(applicationId, BRIDE_IDENTITY,
        "bride-id-new.pdf", "demo-ref-2", 1, NOW.plusSeconds(2));

    assertThat(replaced.version()).isEqualTo(2);
    assertThat(replaced.originalFilename()).isEqualTo("bride-id-new.pdf");
    assertThat(replaced.reference()).isEqualTo("demo-ref-2");
    assertThatThrownBy(() -> repository.provide(applicationId, BRIDE_IDENTITY,
        "stale.pdf", "demo-ref-3", 1, NOW.plusSeconds(3)))
        .isInstanceOf(StaleEvidenceVersionException.class);
  }

  @Test
  void citizenEvidenceWritesAreStateGated() {
    transition("SUBMITTED");

    assertThatThrownBy(() -> repository.provide(applicationId, BRIDE_IDENTITY,
        "bride-id.pdf", "demo-ref-1", 0, NOW))
        .isInstanceOf(ApplicationStateConflictException.class);

    transition("CORRECTION_REQUESTED");
    assertThat(repository.provide(applicationId, BRIDE_IDENTITY,
        "bride-id.pdf", "demo-ref-1", 0, NOW)).isNotNull();
  }

  @Test
  void correctingEvidenceInvalidatesDeclarationsAcceptedBeforeTheReplacement() {
    var created = repository.provide(applicationId, BRIDE_IDENTITY,
        "bride-id.pdf", "demo-ref-1", 0, NOW);
    transition("SUBMITTED");
    repository.review(applicationId, BRIDE_IDENTITY, CORRECTION_REQUIRED,
        "Replace it", created.version(), NOW.plusSeconds(1));
    transition("CORRECTION_REQUESTED");
    var citizenId = applications.findById(applicationId).orElseThrow().ownerId();
    for (var declaration : DeclarationType.required()) {
      jdbc.update("insert into application_declarations "
              + "(application_id, declaration_type, accepted_by, accepted_at, version) values (?, ?, ?, ?, 1)",
          applicationId, declaration.name(), citizenId, java.sql.Timestamp.from(NOW.plusSeconds(2)));
    }

    repository.provide(applicationId, BRIDE_IDENTITY,
        "bride-id-corrected.pdf", "demo-ref-2", 2, NOW.plusSeconds(3));

    assertThat(jdbc.queryForObject(
        "select count(*) from application_declarations where application_id = ?", Integer.class,
        applicationId)).isZero();
  }

  @Test
  void registrarReviewsOnlySubmittedEvidenceWithAnExpectedVersion() {
    var created = repository.provide(applicationId, BRIDE_IDENTITY,
        "bride-id.pdf", "demo-ref-1", 0, NOW);

    assertThatThrownBy(() -> repository.review(applicationId, BRIDE_IDENTITY, ACCEPTED,
        null, created.version(), NOW.plusSeconds(1)))
        .isInstanceOf(ApplicationStateConflictException.class);

    transition("SUBMITTED");
    var reviewed = repository.review(applicationId, BRIDE_IDENTITY, CORRECTION_REQUIRED,
        "Please upload a legible copy", created.version(), NOW.plusSeconds(2));

    assertThat(reviewed.status()).isEqualTo(CORRECTION_REQUIRED);
    assertThat(reviewed.registrarNote()).isEqualTo("Please upload a legible copy");
    assertThat(reviewed.version()).isEqualTo(2);
    assertThatThrownBy(() -> repository.review(applicationId, BRIDE_IDENTITY, ACCEPTED,
        null, created.version(), NOW.plusSeconds(3)))
        .isInstanceOf(StaleEvidenceVersionException.class);
  }

  @Test
  void citizenReplacementWaitsForSubmitAndRejectsTheNewState() throws Exception {
    var created = repository.provide(applicationId, BRIDE_IDENTITY,
        "bride-id.pdf", "demo-ref-1", 0, NOW);

    try (var executor = Executors.newSingleThreadExecutor();
        Connection transition = dataSource.getConnection()) {
      transition.setAutoCommit(false);
      lockApplication(transition);
      Future<RuntimeException> replacement = executor.submit(() -> outcome(() -> repository.provide(
          applicationId, BRIDE_IDENTITY, "replacement.pdf", "demo-ref-2", created.version(), NOW.plusSeconds(1))));

      assertThat(repositoryIsBlockedOnApplication()).isTrue();
      transition(transition, "DRAFT", "SUBMITTED");
      transition.commit();

      assertThat(replacement.get(5, TimeUnit.SECONDS)).isInstanceOf(ApplicationStateConflictException.class);
    }

    assertThat(repository.findAll(applicationId)).singleElement().satisfies(evidence -> {
      assertThat(evidence.reference()).isEqualTo("demo-ref-1");
      assertThat(evidence.version()).isEqualTo(1);
    });
    assertThat(applications.findById(applicationId).orElseThrow().status()).isEqualTo("SUBMITTED");
  }

  @Test
  void registrarReviewWaitsForLeavingSubmittedAndRejectsTheNewState() throws Exception {
    var created = repository.provide(applicationId, BRIDE_IDENTITY,
        "bride-id.pdf", "demo-ref-1", 0, NOW);
    transition("SUBMITTED");

    try (var executor = Executors.newSingleThreadExecutor();
        Connection transition = dataSource.getConnection()) {
      transition.setAutoCommit(false);
      lockApplication(transition);
      Future<RuntimeException> review = executor.submit(() -> outcome(() -> repository.review(
          applicationId, BRIDE_IDENTITY, ACCEPTED, null, created.version(), NOW.plusSeconds(2))));

      assertThat(repositoryIsBlockedOnApplication()).isTrue();
      transition(transition, "SUBMITTED", "CORRECTION_REQUESTED");
      transition.commit();

      assertThat(review.get(5, TimeUnit.SECONDS)).isInstanceOf(ApplicationStateConflictException.class);
    }

    assertThat(repository.findAll(applicationId)).singleElement().satisfies(evidence -> {
      assertThat(evidence.status()).isEqualTo(PROVIDED);
      assertThat(evidence.version()).isEqualTo(1);
    });
    assertThat(applications.findById(applicationId).orElseThrow().status())
        .isEqualTo("CORRECTION_REQUESTED");
  }

  @Test
  void documentSchemaEnforcesMetadataConstraintsAndCascadeDeletion() {
    assertThatThrownBy(() -> jdbc.update("insert into application_documents "
            + "(id, application_id, evidence_type, original_filename, document_reference, status, version, created_at, updated_at) "
            + "values (?, ?, 'NOT_A_TYPE', 'id.pdf', 'bad-type', 'PROVIDED', 1, ?, ?)",
        java.util.UUID.randomUUID(), applicationId, java.sql.Timestamp.from(NOW), java.sql.Timestamp.from(NOW)))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> jdbc.update("insert into application_documents "
            + "(id, application_id, evidence_type, original_filename, document_reference, status, version, created_at, updated_at) "
            + "values (?, ?, 'GROOM_IDENTITY', 'groom.pdf', 'bad-status', 'NOT_REVIEWED', 1, ?, ?)",
        java.util.UUID.randomUUID(), applicationId, java.sql.Timestamp.from(NOW), java.sql.Timestamp.from(NOW)))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> jdbc.update("insert into application_documents "
            + "(id, application_id, evidence_type, original_filename, document_reference, status, version, created_at, updated_at) "
            + "values (?, ?, 'GROOM_IDENTITY', 'groom.pdf', 'https://storage.example/id', 'PROVIDED', 1, ?, ?)",
        java.util.UUID.randomUUID(), applicationId, java.sql.Timestamp.from(NOW), java.sql.Timestamp.from(NOW)))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> jdbc.update("insert into application_documents "
            + "(id, application_id, evidence_type, original_filename, document_reference, status, version, created_at, updated_at) "
            + "values (?, ?, 'GROOM_IDENTITY', '../id.pdf', 'bad-name', 'PROVIDED', 1, ?, ?)",
        java.util.UUID.randomUUID(), applicationId, java.sql.Timestamp.from(NOW), java.sql.Timestamp.from(NOW)))
        .isInstanceOf(DataIntegrityViolationException.class);

    var created = repository.provide(applicationId, BRIDE_IDENTITY,
        "bride-id.pdf", "unique-reference", 0, NOW);
    assertThatThrownBy(() -> jdbc.update("insert into application_documents "
            + "(id, application_id, evidence_type, original_filename, document_reference, status, version, created_at, updated_at) "
            + "values (?, ?, 'GROOM_IDENTITY', 'groom.pdf', 'unique-reference', 'PROVIDED', 1, ?, ?)",
        java.util.UUID.randomUUID(), applicationId, java.sql.Timestamp.from(NOW), java.sql.Timestamp.from(NOW)))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> jdbc.update("insert into application_documents "
            + "(id, application_id, evidence_type, original_filename, document_reference, status, version, created_at, updated_at) "
            + "values (?, ?, 'BRIDE_IDENTITY', 'other.pdf', 'other-reference', 'PROVIDED', 1, ?, ?)",
        java.util.UUID.randomUUID(), applicationId, java.sql.Timestamp.from(NOW), java.sql.Timestamp.from(NOW)))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> jdbc.update("update application_documents set version = 0 where id = ?", created.id()))
        .isInstanceOf(DataIntegrityViolationException.class);

    jdbc.update("delete from marriage_applications where id = ?", applicationId);
    assertThat(jdbc.queryForObject("select count(*) from application_documents where id = ?",
        Integer.class, created.id())).isZero();
  }

  private void transition(String target) {
    var current = applications.findById(applicationId).orElseThrow();
    applications.transition(applicationId, current.version(), current.status(), target,
        "Test transition", users.findById(current.ownerId()).orElseThrow(), NOW.plusSeconds(10));
  }

  private void lockApplication(Connection connection) throws Exception {
    try (var statement = connection.prepareStatement(
        "select status from marriage_applications where id = ? for update")) {
      statement.setObject(1, applicationId);
      statement.executeQuery();
    }
  }

  private void transition(Connection connection, String from, String target) throws Exception {
    try (var statement = connection.prepareStatement("update marriage_applications set status = ?, "
        + "version = version + 1, updated_at = ? where id = ? and status = ?")) {
      statement.setString(1, target);
      statement.setTimestamp(2, java.sql.Timestamp.from(NOW.plusSeconds(20)));
      statement.setObject(3, applicationId);
      statement.setString(4, from);
      assertThat(statement.executeUpdate()).isEqualTo(1);
    }
  }

  private boolean repositoryIsBlockedOnApplication() throws InterruptedException {
    for (int attempt = 0; attempt < 80; attempt++) {
      var waiting = jdbc.queryForObject("select count(*) from pg_stat_activity where "
              + "datname = current_database() and wait_event_type = 'Lock' "
              + "and query like '%marriage_applications%for update%'",
          Integer.class);
      if (waiting != null && waiting > 0) {
        return true;
      }
      Thread.sleep(25);
    }
    return false;
  }

  private RuntimeException outcome(ThrowingRunnable operation) {
    try {
      operation.run();
      return null;
    } catch (RuntimeException exception) {
      return exception;
    }
  }

  @FunctionalInterface
  private interface ThrowingRunnable {
    void run();
  }
}
