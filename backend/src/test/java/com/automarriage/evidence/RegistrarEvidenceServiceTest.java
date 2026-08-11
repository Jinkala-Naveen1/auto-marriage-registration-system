package com.automarriage.evidence;

import static com.automarriage.evidence.EvidenceStatus.ACCEPTED;
import static com.automarriage.evidence.EvidenceStatus.CORRECTION_REQUIRED;
import static com.automarriage.evidence.EvidenceType.BRIDE_IDENTITY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.PostgresIntegrationTest;
import com.automarriage.auth.AuthenticatedPrincipal;
import com.automarriage.auth.ClientType;
import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcUserRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
class RegistrarEvidenceServiceTest extends PostgresIntegrationTest {
  private static final Instant NOW = Instant.parse("2026-08-11T10:15:30Z");

  @Autowired EvidenceService service;
  @Autowired JdbcApplicationRepository applications;
  @Autowired JdbcUserRepository users;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearData() {
    jdbc.update("delete from application_history");
    jdbc.update("delete from marriage_applications");
  }

  @Test
  void correctionReviewRequiresANote() {
    var setup = submittedEvidence("9777777781");

    assertThatThrownBy(() -> service.review(setup.registrar(), setup.applicationId(), BRIDE_IDENTITY,
        new ReviewEvidenceRequest(CORRECTION_REQUIRED, " ", 1)))
        .isInstanceOf(EvidenceException.class)
        .extracting("code").isEqualTo("EVIDENCE_CORRECTION_NOTE_REQUIRED");
  }

  @Test
  void onlyRegistrarCanReviewSubmittedEvidence() {
    var setup = submittedEvidence("9777777782");

    assertThatThrownBy(() -> service.review(setup.citizen(), setup.applicationId(), BRIDE_IDENTITY,
        new ReviewEvidenceRequest(ACCEPTED, null, 1)))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
  }

  @Test
  void registrarReviewUsesEvidenceVersionAndPreservesTheCorrectionNote() {
    var setup = submittedEvidence("9777777783");

    var reviewed = service.review(setup.registrar(), setup.applicationId(), BRIDE_IDENTITY,
        new ReviewEvidenceRequest(CORRECTION_REQUIRED, "Please upload a legible copy", 1));

    assertThat(reviewed.status()).isEqualTo(CORRECTION_REQUIRED);
    assertThat(reviewed.registrarNote()).isEqualTo("Please upload a legible copy");
    assertThat(reviewed.version()).isEqualTo(2);
    assertThatThrownBy(() -> service.review(setup.registrar(), setup.applicationId(), BRIDE_IDENTITY,
        new ReviewEvidenceRequest(ACCEPTED, null, 1)))
        .isInstanceOf(StaleEvidenceVersionException.class);
  }

  @Test
  void acceptedReviewClearsAnExistingCorrectionNote() {
    var setup = submittedEvidence("9777777784");
    var correction = service.review(setup.registrar(), setup.applicationId(), BRIDE_IDENTITY,
        new ReviewEvidenceRequest(CORRECTION_REQUIRED, "Please upload a legible copy", 1));

    var accepted = service.review(setup.registrar(), setup.applicationId(), BRIDE_IDENTITY,
        new ReviewEvidenceRequest(ACCEPTED, "ignored", correction.version()));

    assertThat(accepted.status()).isEqualTo(ACCEPTED);
    assertThat(accepted.registrarNote()).isNull();
  }

  @Test
  void correctionReviewRejectsAnOverlongNoteBeforePersistence() {
    var setup = submittedEvidence("9777777785");

    assertThatThrownBy(() -> service.review(setup.registrar(), setup.applicationId(), BRIDE_IDENTITY,
        new ReviewEvidenceRequest(CORRECTION_REQUIRED, "x".repeat(1001), 1)))
        .isInstanceOf(EvidenceException.class)
        .extracting("code").isEqualTo("EVIDENCE_METADATA_INVALID");
  }

  private Setup submittedEvidence(String mobile) {
    var owner = users.findOrCreateCitizen(mobile);
    var registrar = users.seedRegistrar("9000000000");
    var application = applications.create(owner, TestDrafts.payload("Bride"), NOW);
    service.provide(principal(owner.id(), owner.mobileNumber(), owner.role()), application.id(), BRIDE_IDENTITY,
        new ProvideEvidenceRequest("bride-id.pdf", 0));
    applications.transition(application.id(), application.version(), "DRAFT", "SUBMITTED",
        "Submitted by citizen", owner, NOW.plusSeconds(1));
    return new Setup(application.id(), principal(owner.id(), owner.mobileNumber(), owner.role()),
        principal(registrar.id(), registrar.mobileNumber(), registrar.role()));
  }

  private static AuthenticatedPrincipal principal(UUID id, String mobile, String role) {
    return new AuthenticatedPrincipal(id, mobile, role, UUID.randomUUID(), ClientType.MOBILE);
  }

  private record Setup(UUID applicationId, AuthenticatedPrincipal citizen, AuthenticatedPrincipal registrar) {}
}
