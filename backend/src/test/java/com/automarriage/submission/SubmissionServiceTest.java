package com.automarriage.submission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.PostgresIntegrationTest;
import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.ApplicationPayload;
import com.automarriage.draft.MarriageDetailsDraft;
import com.automarriage.draft.PartyDraft;
import com.automarriage.draft.WitnessDraft;
import com.automarriage.evidence.DeclarationType;
import com.automarriage.evidence.EvidenceType;
import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcDeclarationRepository;
import com.automarriage.persistence.JdbcEvidenceRepository;
import com.automarriage.persistence.JdbcIdempotencyRepository;
import com.automarriage.persistence.JdbcUserRepository;
import com.automarriage.persistence.UserRecord;
import com.automarriage.persistence.StaleApplicationVersionException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
class SubmissionServiceTest extends PostgresIntegrationTest {
  @Autowired SubmissionService service;
  @Autowired JdbcApplicationRepository applications;
  @Autowired JdbcEvidenceRepository evidence;
  @Autowired JdbcDeclarationRepository declarations;
  @Autowired JdbcIdempotencyRepository idempotency;
  @Autowired JdbcUserRepository users;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearData() {
    jdbc.update("delete from certificates");
    jdbc.update("delete from operation_idempotency");
    jdbc.update("delete from application_history");
    jdbc.update("delete from marriage_applications");
  }

  @Test
  void readyDraftTransitionsOnceAndIdenticalReplayReturnsStoredResponse() {
    var owner = users.findOrCreateCitizen("9876543271");
    var application = applications.create(owner, readyPayload(), now());
    prepareSubmissionRequirements(owner, application.id());

    var first = service.submit(owner, application.id(), 0L, "submit-key-101");
    var replay = service.submit(owner, application.id(), 0L, "submit-key-101");

    assertThat(first.status()).isEqualTo("SUBMITTED");
    assertThat(first.version()).isEqualTo(1L);
    assertThat(replay).isEqualTo(first);
    assertThat(applications.findById(application.id()).orElseThrow().history()).hasSize(2);
  }

  @Test
  void sameKeyWithDifferentVersionIsRejected() {
    var owner = users.findOrCreateCitizen("9876543272");
    var application = applications.create(owner, readyPayload(), now());
    prepareSubmissionRequirements(owner, application.id());
    service.submit(owner, application.id(), 0L, "submit-key-102");

    assertThatThrownBy(() -> service.submit(owner, application.id(), 1L, "submit-key-102"))
        .isInstanceOf(IdempotencyKeyReusedException.class);
  }

  @Test
  void incompleteDraftDoesNotCreateAHistoryOrIdempotencyResult() {
    var owner = users.findOrCreateCitizen("9876543273");
    var application = applications.create(
        owner, new ApplicationPayload(ApplicationDraft.empty(), Map.of()), now());

    assertThatThrownBy(() -> service.submit(owner, application.id(), 0L, "submit-key-103"))
        .isInstanceOf(SubmissionNotReadyException.class);
    assertThat(applications.findById(application.id()).orElseThrow().status()).isEqualTo("DRAFT");
    assertThat(applications.findById(application.id()).orElseThrow().history()).hasSize(1);
    assertThat(idempotency.find(owner.id(), "SUBMIT_APPLICATION", "submit-key-103")).isEmpty();
  }

  @Test
  void anotherCitizenAndAStaleVersionCannotSubmit() {
    var owner = users.findOrCreateCitizen("9876543274");
    var otherCitizen = users.findOrCreateCitizen("9876543275");
    var application = applications.create(owner, readyPayload(), now());

    assertThatThrownBy(() -> service.submit(otherCitizen, application.id(), 0L, "submit-key-104"))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
    assertThatThrownBy(() -> service.submit(owner, application.id(), 99L, "submit-key-105"))
        .isInstanceOf(StaleApplicationVersionException.class);
  }

  @Test
  void simultaneousRequestsWithTheSameKeyReturnOneCanonicalResponse() throws Exception {
    var owner = users.findOrCreateCitizen("9876543276");
    var application = applications.create(owner, readyPayload(), now());
    prepareSubmissionRequirements(owner, application.id());
    var start = new CountDownLatch(1);
    try (var executor = Executors.newFixedThreadPool(2)) {
      var first = executor.submit(() -> {
        start.await(5, TimeUnit.SECONDS);
        return service.submit(owner, application.id(), 0L, "submit-key-106");
      });
      var second = executor.submit(() -> {
        start.await(5, TimeUnit.SECONDS);
        return service.submit(owner, application.id(), 0L, "submit-key-106");
      });

      start.countDown();
      assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(second.get(10, TimeUnit.SECONDS));
      assertThat(applications.findById(application.id()).orElseThrow().history()).hasSize(2);
    }
  }

  @Test
  void simultaneousRequestsWithDifferentKeysProduceOneStaleVersion() throws Exception {
    var owner = users.findOrCreateCitizen("9876543277");
    var application = applications.create(owner, readyPayload(), now());
    prepareSubmissionRequirements(owner, application.id());
    var start = new CountDownLatch(1);
    try (var executor = Executors.newFixedThreadPool(2)) {
      var first = executor.submit(() -> {
        start.await(5, TimeUnit.SECONDS);
        return service.submit(owner, application.id(), 0L, "submit-key-107");
      });
      var second = executor.submit(() -> {
        start.await(5, TimeUnit.SECONDS);
        return service.submit(owner, application.id(), 0L, "submit-key-108");
      });

      start.countDown();
      int successes = 0;
      int stale = 0;
      for (var future : List.of(first, second)) {
        try {
          future.get(10, TimeUnit.SECONDS);
          successes++;
        } catch (ExecutionException exception) {
          assertThat(exception.getCause()).isInstanceOf(StaleApplicationVersionException.class);
          stale++;
        }
      }
      assertThat(successes).isEqualTo(1);
      assertThat(stale).isEqualTo(1);
      assertThat(applications.findById(application.id()).orElseThrow().history()).hasSize(2);
    }
  }

  @Test
  void correctionResubmissionUsesReadinessAndCanonicalReplay() {
    var owner = users.findOrCreateCitizen("9876543278");
    var registrar = users.seedRegistrar("9000000000");
    var application = applications.create(owner, readyPayload(), now());
    prepareSubmissionRequirements(owner, application.id());
    service.submit(owner, application.id(), 0L, "submit-key-109");
    applications.transition(
        application.id(), 1L, "SUBMITTED", "CORRECTION_REQUESTED", "Correct venue",
        registrar, now().plusSeconds(1));

    var resubmitted = service.submit(owner, application.id(), 2L, "submit-key-110");
    var replay = service.submit(owner, application.id(), 2L, "submit-key-110");

    assertThat(resubmitted.status()).isEqualTo("SUBMITTED");
    assertThat(resubmitted.version()).isEqualTo(3L);
    assertThat(replay).isEqualTo(resubmitted);
    assertThat(applications.findById(application.id()).orElseThrow().history()).hasSize(4);
  }

  @Test
  void completedReplayDoesNotReevaluateEvidenceOrDeclarations() {
    var owner = users.findOrCreateCitizen("9876543279");
    var application = applications.create(owner, readyPayload(), now());
    prepareSubmissionRequirements(owner, application.id());
    var submitted = service.submit(owner, application.id(), 0L, "submit-key-111");

    jdbc.update("delete from application_documents where application_id = ?", application.id());
    jdbc.update("delete from application_declarations where application_id = ?", application.id());

    assertThat(service.submit(owner, application.id(), 0L, "submit-key-111")).isEqualTo(submitted);
  }

  private static ApplicationPayload readyPayload() {
    return new ApplicationPayload(new ApplicationDraft(
        1,
        null,
        new PartyDraft("Bride", LocalDate.of(2000, 1, 1), null, null, null),
        new PartyDraft("Groom", LocalDate.of(1999, 1, 1), null, null, null),
        new MarriageDetailsDraft(LocalDate.of(2026, 8, 9), "Venue", "Hyderabad", null, null),
        List.of(
            new WitnessDraft(null, "Witness One", null, null, null),
            new WitnessDraft(null, "Witness Two", null, null, null)),
        null), Map.of());
  }

  private static Instant now() {
    return Instant.parse("2026-08-09T10:15:30Z");
  }

  private void prepareSubmissionRequirements(UserRecord owner, java.util.UUID applicationId) {
    for (var type : EvidenceType.values()) {
      evidence.provide(applicationId, type, type.name().toLowerCase() + ".pdf",
          "reference-" + type.name(), 0, now());
    }
    declarations.acceptAll(applicationId, owner.id(), DeclarationType.required(), now());
  }
}
