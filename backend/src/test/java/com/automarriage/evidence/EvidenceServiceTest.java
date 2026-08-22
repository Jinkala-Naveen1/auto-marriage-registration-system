package com.automarriage.evidence;

import static com.automarriage.evidence.EvidenceType.BRIDE_IDENTITY;
import static com.automarriage.evidence.EvidenceType.GROOM_IDENTITY;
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
class EvidenceServiceTest extends PostgresIntegrationTest {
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
  void citizenProvidesOpaqueMetadataAndCanListIt() {
    var owner = users.findOrCreateCitizen("9777777701");
    var application = applications.create(owner, TestDrafts.payload("Bride"), NOW);

    var provided = service.provide(principal(owner.id(), owner.mobileNumber(), owner.role()),
        application.id(), BRIDE_IDENTITY, new ProvideEvidenceRequest("bride-id.pdf", 0));

    assertThat(provided.type()).isEqualTo(BRIDE_IDENTITY);
    assertThat(provided.originalFilename()).isEqualTo("bride-id.pdf");
    assertThat(provided.reference()).matches("[A-Za-z0-9_-]{43}");
    assertThat(provided.status()).isEqualTo(EvidenceStatus.PROVIDED);
    assertThat(provided.version()).isEqualTo(1);
    assertThat(service.list(principal(owner.id(), owner.mobileNumber(), owner.role()), application.id()))
        .containsExactly(provided);
  }

  @Test
  void ownerCanReplaceEvidenceAfterCorrectionRequestButNotAfterSubmission() {
    var owner = users.findOrCreateCitizen("9777777702");
    var registrar = users.seedRegistrar("9000000000");
    var application = applications.create(owner, TestDrafts.payload("Bride"), NOW);
    var actor = principal(owner.id(), owner.mobileNumber(), owner.role());
    var first = service.provide(actor, application.id(), BRIDE_IDENTITY,
        new ProvideEvidenceRequest("first.pdf", 0));
    var correction = applications.findById(application.id()).orElseThrow();
    applications.transition(application.id(), correction.version(), "DRAFT", "CORRECTION_REQUESTED",
        "Replace identity", registrar, NOW.plusSeconds(1));

    var replaced = service.provide(actor, application.id(), BRIDE_IDENTITY,
        new ProvideEvidenceRequest("replacement.pdf", first.version()));

    assertThat(replaced.originalFilename()).isEqualTo("replacement.pdf");
    assertThat(replaced.version()).isEqualTo(2);
    var submitted = applications.findById(application.id()).orElseThrow();
    applications.transition(application.id(), submitted.version(), "CORRECTION_REQUESTED", "SUBMITTED",
        "Resubmitted", owner, NOW.plusSeconds(2));
    assertThatThrownBy(() -> service.provide(actor, application.id(), GROOM_IDENTITY,
        new ProvideEvidenceRequest("groom.pdf", 0)))
        .isInstanceOf(ApplicationStateConflictException.class);
  }

  @Test
  void citizensCannotDiscoverOrMutateAnotherCitizensApplication() {
    var owner = users.findOrCreateCitizen("9777777703");
    var other = users.findOrCreateCitizen("9777777704");
    var application = applications.create(owner, TestDrafts.payload("Bride"), NOW);
    var otherPrincipal = principal(other.id(), other.mobileNumber(), other.role());

    assertNotFound(() -> service.list(otherPrincipal, application.id()));
    assertNotFound(() -> service.provide(otherPrincipal, application.id(), BRIDE_IDENTITY,
        new ProvideEvidenceRequest("bride-id.pdf", 0)));
    assertNotFound(() -> service.list(otherPrincipal, UUID.randomUUID()));
  }

  @Test
  void registrarCannotReadOrMutateCitizenEvidence() {
    var owner = users.findOrCreateCitizen("9777777705");
    var registrar = users.seedRegistrar("9000000000");
    var application = applications.create(owner, TestDrafts.payload("Bride"), NOW);
    var registrarPrincipal = principal(registrar.id(), registrar.mobileNumber(), registrar.role());

    assertForbidden(() -> service.list(registrarPrincipal, application.id()));
    assertForbidden(() -> service.provide(registrarPrincipal, application.id(), BRIDE_IDENTITY,
        new ProvideEvidenceRequest("bride-id.pdf", 0)));
  }

  @Test
  void staleEvidenceVersionAndUnsafeFilenameAreRejected() {
    var owner = users.findOrCreateCitizen("9777777706");
    var application = applications.create(owner, TestDrafts.payload("Bride"), NOW);
    var actor = principal(owner.id(), owner.mobileNumber(), owner.role());
    service.provide(actor, application.id(), BRIDE_IDENTITY, new ProvideEvidenceRequest("first.pdf", 0));

    assertThatThrownBy(() -> service.provide(actor, application.id(), BRIDE_IDENTITY,
        new ProvideEvidenceRequest("second.pdf", 0)))
        .isInstanceOf(StaleEvidenceVersionException.class);
    assertThatThrownBy(() -> service.provide(actor, application.id(), GROOM_IDENTITY,
        new ProvideEvidenceRequest("../groom.pdf", 0)))
        .isInstanceOf(EvidenceException.class)
        .extracting("code").isEqualTo("EVIDENCE_METADATA_INVALID");
  }

  private static AuthenticatedPrincipal principal(UUID id, String mobile, String role) {
    return new AuthenticatedPrincipal(id, mobile, role, UUID.randomUUID(), ClientType.MOBILE);
  }

  private static void assertNotFound(ThrowingRunnable operation) {
    assertThatThrownBy(operation::run).isInstanceOfSatisfying(ResponseStatusException.class,
        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
  }

  private static void assertForbidden(ThrowingRunnable operation) {
    assertThatThrownBy(operation::run).isInstanceOfSatisfying(ResponseStatusException.class,
        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
  }

  @FunctionalInterface
  private interface ThrowingRunnable {
    void run();
  }
}
