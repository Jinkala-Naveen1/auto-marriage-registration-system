package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;

import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.ApplicationPayload;
import com.automarriage.draft.PartyDraft;
import com.automarriage.evidence.EvidenceException;
import com.automarriage.evidence.EvidenceRepository;
import com.automarriage.evidence.EvidenceStatus;
import com.automarriage.evidence.EvidenceType;
import java.sql.Timestamp;
import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcCertificateRepository;
import com.automarriage.persistence.JdbcUserRepository;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest
class JdbcCertificateRepositoryTest extends PostgresIntegrationTest {
  @MockitoSpyBean JdbcCertificateRepository repository;
  @Autowired JdbcApplicationRepository applications;
  @Autowired JdbcUserRepository users;
  @Autowired Store store;
  @Autowired JdbcTemplate jdbc;
  @Autowired EvidenceRepository evidence;
  @Autowired DataSource dataSource;

  @BeforeEach
  void clearApplications() {
    jdbc.update("delete from certificates");
    jdbc.update("delete from application_history");
    jdbc.update("delete from marriage_applications");
  }

  @Test
  void createDraftPersistsOneReplayableCertificateForAnApplication() {
    var owner = users.findOrCreateCitizen("9876543211");
    var application = applications.create(
        owner, payload("Anita"), Instant.parse("2026-08-09T10:15:30Z"));

    var created = repository.createDraft(application.id());
    var replayed = repository.createDraft(application.id());

    assertThat(replayed).isEqualTo(created);
    assertThat(created.applicationId()).isEqualTo(application.id());
    assertThat(created.certificateNumber()).startsWith("DRAFT-CERT-");
    assertThat(created.verificationCode()).isNotBlank();
    assertThat(created.draft()).isTrue();
    assertThat(jdbc.queryForObject(
        "select count(*) from certificates where application_id = ?",
        Integer.class, application.id())).isEqualTo(1);
    assertThat(repository.findByApplicationId(application.id())).contains(created);
    assertThat(repository.findByVerificationCode(created.verificationCode())).contains(created);
  }

  @Test
  void differentApplicationsReceiveDifferentCertificateNumbersAndVerificationCodes() {
    var owner = users.findOrCreateCitizen("9876543212");
    var firstApplication = applications.create(
        owner, payload("Anita"), Instant.parse("2026-08-09T10:15:30Z"));
    var secondApplication = applications.create(
        owner, payload("Beena"), Instant.parse("2026-08-09T10:15:31Z"));

    var first = repository.createDraft(firstApplication.id());
    var second = repository.createDraft(secondApplication.id());

    assertThat(second.id()).isNotEqualTo(first.id());
    assertThat(second.certificateNumber()).isNotEqualTo(first.certificateNumber());
    assertThat(second.verificationCode()).isNotEqualTo(first.verificationCode());
  }

  @Test
  void certificateFailureRollsBackApproval() {
    var owner = users.findOrCreateCitizen("9876543213");
    var registrar = users.seedRegistrar("9000000000");
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var draft = applications.create(owner, payload("Anita"), now);
    var submitted = applications.transition(
        draft.id(), draft.version(), "DRAFT", "SUBMITTED", "Submitted by citizen", owner,
        now.plusSeconds(1));
    acceptAllEvidence(submitted.id(), now.plusSeconds(2));
    doThrow(new DataAccessResourceFailureException("simulated certificate write failure"))
        .when(repository).createDraft(submitted.id());

    assertThatThrownBy(() -> store.decide(
        new Store.User(registrar.id().toString(), registrar.mobileNumber(), registrar.role()),
        submitted.id().toString(), "approve", null))
        .isInstanceOf(DataAccessResourceFailureException.class);

    assertThat(applications.findById(submitted.id()).orElseThrow()).isEqualTo(submitted);
    assertThat(repository.findByApplicationId(submitted.id())).isEmpty();
  }

  @Test
  void approvalDoesNotTransitionWhenEvidenceReviewIsIncomplete() {
    var owner = users.findOrCreateCitizen("9876543214");
    var registrar = users.seedRegistrar("9000000000");
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var draft = applications.create(owner, payload("Anita"), now);
    var submitted = applications.transition(
        draft.id(), draft.version(), "DRAFT", "SUBMITTED", "Submitted by citizen", owner,
        now.plusSeconds(1));

    assertThatThrownBy(() -> store.decide(
        new Store.User(registrar.id().toString(), registrar.mobileNumber(), registrar.role()),
        submitted.id().toString(), "approve", null))
        .isInstanceOf(EvidenceException.class)
        .extracting("code").isEqualTo("EVIDENCE_REVIEW_INCOMPLETE");

    assertThat(applications.findById(submitted.id()).orElseThrow()).isEqualTo(submitted);
    assertThat(repository.findByApplicationId(submitted.id())).isEmpty();
  }

  @Test
  void approvalWaitsForAnInFlightReviewAndRejectsTheNewCorrectionRequirement() throws Exception {
    var owner = users.findOrCreateCitizen("9876543215");
    var registrar = users.seedRegistrar("9000000000");
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var draft = applications.create(owner, payload("Anita"), now);
    var submitted = applications.transition(
        draft.id(), draft.version(), "DRAFT", "SUBMITTED", "Submitted by citizen", owner,
        now.plusSeconds(1));
    acceptAllEvidence(submitted.id(), now.plusSeconds(2));

    try (var executor = Executors.newFixedThreadPool(2);
        var gate = dataSource.getConnection()) {
      gate.setAutoCommit(false);
      lockApplication(gate, submitted.id());
      Future<RuntimeException> review = executor.submit(() -> outcome(() -> evidence.review(
          submitted.id(), EvidenceType.BRIDE_IDENTITY, EvidenceStatus.CORRECTION_REQUIRED,
          "Replace the identity evidence", 1, now.plusSeconds(3))));
      assertThat(repositoryIsBlockedOnApplication()).isTrue();
      Future<RuntimeException> approval = executor.submit(() -> outcome(() -> store.decide(
          new Store.User(registrar.id().toString(), registrar.mobileNumber(), registrar.role()),
          submitted.id().toString(), "approve", null)));

      gate.commit();

      assertThat(review.get(5, TimeUnit.SECONDS)).isNull();
      assertThat(approval.get(5, TimeUnit.SECONDS))
          .isInstanceOf(EvidenceException.class)
          .extracting("code").isEqualTo("EVIDENCE_REVIEW_INCOMPLETE");
    }

    assertThat(applications.findById(submitted.id()).orElseThrow().status()).isEqualTo("SUBMITTED");
    assertThat(repository.findByApplicationId(submitted.id())).isEmpty();
  }

  private static ApplicationPayload payload(String brideName) {
    return new ApplicationPayload(
        new ApplicationDraft(1, null, new PartyDraft(brideName, null, null, null, null),
            null, null, null, null), Map.of());
  }

  private void acceptAllEvidence(java.util.UUID applicationId, Instant now) {
    for (var type : EvidenceType.required()) {
      jdbc.update("insert into application_documents (id, application_id, evidence_type, original_filename, "
              + "document_reference, status, registrar_note, version, created_at, updated_at) "
              + "values (?, ?, ?, ?, ?, 'ACCEPTED', null, 1, ?, ?)",
          java.util.UUID.randomUUID(), applicationId, type.name(), type.name().toLowerCase() + ".pdf",
          "reference-" + type.name(), Timestamp.from(now), Timestamp.from(now));
    }
  }

  private void lockApplication(java.sql.Connection connection, java.util.UUID applicationId) throws Exception {
    try (var statement = connection.prepareStatement(
        "select id from marriage_applications where id = ? for update")) {
      statement.setObject(1, applicationId);
      statement.executeQuery();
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
