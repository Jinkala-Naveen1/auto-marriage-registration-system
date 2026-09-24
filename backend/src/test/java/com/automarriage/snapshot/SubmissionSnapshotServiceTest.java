package com.automarriage.snapshot;

import static org.assertj.core.api.Assertions.assertThat;

import com.automarriage.PostgresIntegrationTest;
import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.ApplicationPayload;
import com.automarriage.draft.IdentityMetadataDraft;
import com.automarriage.draft.MarriageDetailsDraft;
import com.automarriage.draft.PartyDraft;
import com.automarriage.draft.WitnessDraft;
import com.automarriage.evidence.DeclarationType;
import com.automarriage.evidence.EvidenceType;
import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcDeclarationRepository;
import com.automarriage.persistence.JdbcEvidenceRepository;
import com.automarriage.persistence.JdbcUserRepository;
import com.automarriage.submission.SubmissionService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class SubmissionSnapshotServiceTest extends PostgresIntegrationTest {
  @Autowired SubmissionService submissionService;
  @Autowired SubmissionSnapshotService snapshotService;
  @Autowired SubmissionSnapshotRepository snapshots;
  @Autowired JdbcApplicationRepository applications;
  @Autowired JdbcEvidenceRepository evidence;
  @Autowired JdbcDeclarationRepository declarations;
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
  void successfulSubmitCreatesExactlyOneSnapshot() {
    var owner = users.findOrCreateCitizen("9888800001");
    var application = applications.create(owner, readyPayload(), now());
    provideDocuments(application.id());
    declarations.acceptAll(application.id(), owner.id(), DeclarationType.required(), now());

    submissionService.submit(owner, application.id(), 0L, "snapshot-key-1");

    assertThat(snapshots.listVersions(application.id())).hasSize(1);
    var snapshot = snapshots.findLatest(application.id()).orElseThrow();
    assertThat(snapshot.submissionNumber()).isEqualTo(1);
    assertThat(snapshot.applicationVersion()).isEqualTo(1L);
    assertThat(snapshot.documents()).hasSize(EvidenceType.values().length);
    assertThat(snapshot.acceptedDeclarations()).isEqualTo(DeclarationType.required());
  }

  @Test
  void idempotentRetryDoesNotDuplicateTheSnapshot() {
    var owner = users.findOrCreateCitizen("9888800002");
    var application = applications.create(owner, readyPayload(), now());
    provideDocuments(application.id());
    declarations.acceptAll(application.id(), owner.id(), DeclarationType.required(), now());

    submissionService.submit(owner, application.id(), 0L, "snapshot-key-2");
    submissionService.submit(owner, application.id(), 0L, "snapshot-key-2");

    assertThat(snapshots.listVersions(application.id())).hasSize(1);
  }

  @Test
  void resubmissionAfterCorrectionCreatesTheNextSubmissionNumber() {
    var owner = users.findOrCreateCitizen("9888800003");
    var registrar = users.seedRegistrar("9000000001");
    var application = applications.create(owner, readyPayload(), now());
    provideDocuments(application.id());
    declarations.acceptAll(application.id(), owner.id(), DeclarationType.required(), now());
    submissionService.submit(owner, application.id(), 0L, "snapshot-key-3");
    applications.transition(application.id(), 1L, "SUBMITTED", "CORRECTION_REQUESTED",
        "Correct venue", registrar, now().plusSeconds(1));
    evidence.store(application.id(), EvidenceType.MARRIAGE_EVIDENCE, "marriage-2.pdf", "reference-marriage-2",
        "storage/marriage-2", "b".repeat(64), "application/pdf", 2048, 1L, now().plusSeconds(2));
    declarations.acceptAll(application.id(), owner.id(), DeclarationType.required(), now().plusSeconds(2));

    submissionService.submit(owner, application.id(), 2L, "snapshot-key-4");

    var versions = snapshots.listVersions(application.id());
    assertThat(versions).hasSize(2);
    assertThat(versions.get(0).submissionNumber()).isEqualTo(2);

    var first = snapshots.findByNumber(application.id(), 1).orElseThrow();
    var second = snapshots.findByNumber(application.id(), 2).orElseThrow();
    var firstMarriageDocument = first.documents().stream()
        .filter(document -> document.type() == EvidenceType.MARRIAGE_EVIDENCE).findFirst().orElseThrow();
    var secondMarriageDocument = second.documents().stream()
        .filter(document -> document.type() == EvidenceType.MARRIAGE_EVIDENCE).findFirst().orElseThrow();
    assertThat(firstMarriageDocument.storageReference()).isEqualTo("storage/MARRIAGE_EVIDENCE");
    assertThat(secondMarriageDocument.storageReference()).isEqualTo("storage/marriage-2");
  }

  @Test
  void anEarlierSnapshotIsUnaffectedByALaterDocumentReplacement() {
    var owner = users.findOrCreateCitizen("9888800004");
    var registrar = users.seedRegistrar("9000000002");
    var application = applications.create(owner, readyPayload(), now());
    provideDocuments(application.id());
    declarations.acceptAll(application.id(), owner.id(), DeclarationType.required(), now());
    submissionService.submit(owner, application.id(), 0L, "snapshot-key-5");
    var firstSnapshot = snapshots.findByNumber(application.id(), 1).orElseThrow();

    applications.transition(application.id(), 1L, "SUBMITTED", "CORRECTION_REQUESTED",
        "Correct identity", registrar, now().plusSeconds(1));
    evidence.store(application.id(), EvidenceType.BRIDE_IDENTITY, "bride-identity-2.pdf",
        "reference-bride-2", "storage/bride-2", "c".repeat(64), "application/pdf", 4096, 1L,
        now().plusSeconds(2));
    declarations.acceptAll(application.id(), owner.id(), DeclarationType.required(), now().plusSeconds(2));
    submissionService.submit(owner, application.id(), 2L, "snapshot-key-6");

    var firstAfterCorrection = snapshots.findByNumber(application.id(), 1).orElseThrow();
    assertThat(firstAfterCorrection).isEqualTo(firstSnapshot);
    var firstBrideDocument = firstAfterCorrection.documents().stream()
        .filter(document -> document.type() == EvidenceType.BRIDE_IDENTITY).findFirst().orElseThrow();
    assertThat(firstBrideDocument.storageReference()).isEqualTo("storage/BRIDE_IDENTITY");
  }

  @Test
  void maskedResponseKeepsOnlyTheLastFourIdentityCharacters() {
    var owner = users.findOrCreateCitizen("9888800005");
    var draft = readyPayload().draft();
    var identified = new ApplicationDraft(draft.schemaVersion(), draft.application(),
        new PartyDraft(draft.bride().legalName(), draft.bride().dateOfBirth(), null,
            new IdentityMetadataDraft("AADHAAR", "123456789012"), null),
        draft.groom(), draft.marriage(), draft.witnesses(), draft.progress());
    var application = applications.create(owner, new ApplicationPayload(identified, Map.of()), now());
    provideDocuments(application.id());
    declarations.acceptAll(application.id(), owner.id(), DeclarationType.required(), now());
    submissionService.submit(owner, application.id(), 0L, "snapshot-key-7");

    var response = snapshotService.getLatest(principal(owner), application.id());

    assertThat(response.draft().bride().identity().value()).isEqualTo("********9012");
  }

  private void provideDocuments(java.util.UUID applicationId) {
    for (var type : EvidenceType.values()) {
      evidence.store(applicationId, type, type.name().toLowerCase() + ".pdf", "reference-" + type.name(),
          "storage/" + type.name(), "a".repeat(64), "application/pdf", 1024, 0L, now());
    }
  }

  private static com.automarriage.auth.AuthenticatedPrincipal principal(com.automarriage.persistence.UserRecord owner) {
    return new com.automarriage.auth.AuthenticatedPrincipal(
        owner.id(), owner.mobileNumber(), owner.role(), java.util.UUID.randomUUID(),
        com.automarriage.auth.ClientType.WEB);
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
}
