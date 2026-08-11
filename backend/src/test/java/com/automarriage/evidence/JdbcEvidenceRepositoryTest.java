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
import java.time.Instant;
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
  void documentSchemaEnforcesMetadataConstraintsAndCascadeDeletion() {
    assertThatThrownBy(() -> jdbc.update("insert into application_documents "
            + "(id, application_id, evidence_type, original_filename, document_reference, status, version, created_at, updated_at) "
            + "values (?, ?, 'NOT_A_TYPE', 'id.pdf', 'bad-type', 'PROVIDED', 1, ?, ?)",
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
}
