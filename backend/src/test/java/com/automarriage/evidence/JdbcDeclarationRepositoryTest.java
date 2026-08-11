package com.automarriage.evidence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.PostgresIntegrationTest;
import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcDeclarationRepository;
import com.automarriage.persistence.JdbcUserRepository;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class JdbcDeclarationRepositoryTest extends PostgresIntegrationTest {
  private static final Instant NOW = Instant.parse("2026-08-11T00:00:00Z");

  @Autowired JdbcDeclarationRepository repository;
  @Autowired JdbcApplicationRepository applications;
  @Autowired JdbcUserRepository users;
  @Autowired JdbcTemplate jdbc;

  private java.util.UUID applicationId;
  private java.util.UUID citizenId;

  @BeforeEach
  void setUpApplication() {
    jdbc.update("delete from certificates");
    jdbc.update("delete from marriage_applications");
    var citizen = users.findOrCreateCitizen("9876543252");
    citizenId = citizen.id();
    applicationId = applications.create(citizen, TestDrafts.payload("Beena"), NOW).id();
  }

  @Test
  void declarationsCanBeAcceptedAndInvalidated() {
    var accepted = repository.acceptAll(applicationId, citizenId, DeclarationType.required(), NOW);

    assertThat(accepted).hasSize(2);
    assertThat(accepted).extracting(ApplicationDeclaration::version).containsOnly(1L);
    assertThat(accepted).extracting(ApplicationDeclaration::acceptedBy).containsOnly(citizenId);
    assertThat(repository.invalidateAll(applicationId)).isEqualTo(2);
    assertThat(repository.findAll(applicationId)).isEmpty();
  }

  @Test
  void partialDeclarationAcceptanceIsRejectedWithoutPersistingAnything() {
    assertThatThrownBy(() -> repository.acceptAll(applicationId, citizenId,
        java.util.Set.of(DeclarationType.INFORMATION_ACCURATE), NOW))
        .isInstanceOf(EvidenceException.class)
        .extracting("code").isEqualTo("DECLARATION_REQUIRED");

    assertThat(repository.findAll(applicationId)).isEmpty();
  }

  @Test
  void declarationWritesAreStateGated() {
    transition("SUBMITTED");

    assertThatThrownBy(() -> repository.acceptAll(applicationId, citizenId,
        DeclarationType.required(), NOW))
        .isInstanceOf(ApplicationStateConflictException.class);

    transition("CORRECTION_REQUESTED");
    assertThat(repository.acceptAll(applicationId, citizenId, DeclarationType.required(), NOW))
        .hasSize(2);
  }

  @Test
  void declarationSchemaEnforcesTypesPositiveVersionsAndCascadeDeletion() {
    assertThatThrownBy(() -> jdbc.update("insert into application_declarations "
            + "(application_id, declaration_type, accepted_by, accepted_at, version) "
            + "values (?, 'NOT_A_DECLARATION', ?, ?, 1)",
        applicationId, citizenId, java.sql.Timestamp.from(NOW)))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> jdbc.update("insert into application_declarations "
            + "(application_id, declaration_type, accepted_by, accepted_at, version) "
            + "values (?, 'BOTH_PARTIES_CONSENT', ?, ?, 1)",
        applicationId, java.util.UUID.randomUUID(), java.sql.Timestamp.from(NOW)))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> jdbc.update("insert into application_declarations "
            + "(application_id, declaration_type, accepted_by, accepted_at, version) "
            + "values (?, 'INFORMATION_ACCURATE', ?, ?, 0)",
        applicationId, citizenId, java.sql.Timestamp.from(NOW)))
        .isInstanceOf(DataIntegrityViolationException.class);

    repository.acceptAll(applicationId, citizenId, DeclarationType.required(), NOW);
    assertThatThrownBy(() -> jdbc.update("insert into application_declarations "
            + "(application_id, declaration_type, accepted_by, accepted_at, version) "
            + "values (?, 'INFORMATION_ACCURATE', ?, ?, 1)",
        applicationId, citizenId, java.sql.Timestamp.from(NOW)))
        .isInstanceOf(DataIntegrityViolationException.class);

    jdbc.update("delete from marriage_applications where id = ?", applicationId);
    assertThat(jdbc.queryForObject("select count(*) from application_declarations where application_id = ?",
        Integer.class, applicationId)).isZero();
  }

  private void transition(String target) {
    var current = applications.findById(applicationId).orElseThrow();
    applications.transition(applicationId, current.version(), current.status(), target,
        "Test transition", users.findById(current.ownerId()).orElseThrow(), NOW.plusSeconds(10));
  }
}
