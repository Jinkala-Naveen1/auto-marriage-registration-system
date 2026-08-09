package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;

import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.ApplicationPayload;
import com.automarriage.draft.PartyDraft;
import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcCertificateRepository;
import com.automarriage.persistence.JdbcUserRepository;
import java.time.Instant;
import java.util.Map;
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
    doThrow(new DataAccessResourceFailureException("simulated certificate write failure"))
        .when(repository).createDraft(submitted.id());

    assertThatThrownBy(() -> store.decide(
        new Store.User(registrar.id().toString(), registrar.mobileNumber(), registrar.role()),
        submitted.id().toString(), "approve", null))
        .isInstanceOf(DataAccessResourceFailureException.class);

    assertThat(applications.findById(submitted.id()).orElseThrow()).isEqualTo(submitted);
    assertThat(repository.findByApplicationId(submitted.id())).isEmpty();
  }

  private static ApplicationPayload payload(String brideName) {
    return new ApplicationPayload(
        new ApplicationDraft(1, null, new PartyDraft(brideName, null, null, null, null),
            null, null, null, null), Map.of());
  }
}
