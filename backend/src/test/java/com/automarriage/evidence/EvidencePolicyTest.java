package com.automarriage.evidence;

import static com.automarriage.evidence.DeclarationType.BOTH_PARTIES_CONSENT;
import static com.automarriage.evidence.DeclarationType.INFORMATION_ACCURATE;
import static com.automarriage.evidence.EvidenceStatus.ACCEPTED;
import static com.automarriage.evidence.EvidenceStatus.PROVIDED;
import static com.automarriage.evidence.EvidenceType.ADDRESS_PROOF;
import static com.automarriage.evidence.EvidenceType.BRIDE_AGE_PROOF;
import static com.automarriage.evidence.EvidenceType.BRIDE_IDENTITY;
import static com.automarriage.evidence.EvidenceType.GROOM_AGE_PROOF;
import static com.automarriage.evidence.EvidenceType.GROOM_IDENTITY;
import static com.automarriage.evidence.EvidenceType.MARRIAGE_EVIDENCE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EvidencePolicyTest {
  private static final Instant NOW = Instant.parse("2026-08-11T00:00:00Z");
  private final EvidencePolicy policy = new EvidencePolicy();

  @Test
  void policyUsesTheClosedDemoChecklist() {
    assertThat(EvidenceType.required()).containsExactlyInAnyOrder(
        BRIDE_IDENTITY, GROOM_IDENTITY, BRIDE_AGE_PROOF,
        GROOM_AGE_PROOF, ADDRESS_PROOF, MARRIAGE_EVIDENCE);
    assertThat(DeclarationType.required()).containsExactlyInAnyOrder(
        INFORMATION_ACCURATE, BOTH_PARTIES_CONSENT);
  }

  @Test
  void requiredChecklistsAreImmutable() {
    assertThatThrownBy(() -> EvidenceType.required().remove(BRIDE_IDENTITY))
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> DeclarationType.required().remove(INFORMATION_ACCURATE))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void filenameRejectsPathsUrlsAndUnsupportedCharacters() {
    assertInvalidFilename("../passport.pdf");
    assertInvalidFilename("https://files.example/id.pdf");
    assertInvalidFilename("Bride@Id.pdf");

    assertThat(policy.safeFilename("Bride-ID 2026.pdf")).isEqualTo("Bride-ID 2026.pdf");
  }

  @Test
  void filenameTrimsValidNamesAndRejectsBlankOrOverlongNames() {
    assertThat(policy.safeFilename("  Bride-ID 2026.pdf  ")).isEqualTo("Bride-ID 2026.pdf");
    assertInvalidFilename("   ");
    assertInvalidFilename("a".repeat(121));
  }

  @Test
  void filenameRejectsLongUnpaddedBase64LikePayloads() {
    assertInvalidFilename("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJ");
  }

  @Test
  void evidenceConstructionRejectsUnsafeFilenameMetadata() {
    assertInvalidEvidenceFilename("../passport.pdf");
    assertInvalidEvidenceFilename("https://files.example/id.pdf");
    assertInvalidEvidenceFilename("data:application/pdf;base64,SGVsbG8");
    assertInvalidEvidenceFilename("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJ");
  }

  @Test
  void incompleteEvidenceIsRejectedForSubmission() {
    assertThatThrownBy(() -> policy.requireComplete(
        EnumSet.complementOf(EnumSet.of(MARRIAGE_EVIDENCE)), DeclarationType.required()))
        .isInstanceOf(EvidenceException.class)
        .extracting("code").isEqualTo("EVIDENCE_REQUIRED");
  }

  @Test
  void incompleteDeclarationsAreRejectedForSubmission() {
    assertThatThrownBy(() -> policy.requireComplete(
        EvidenceType.required(), EnumSet.of(INFORMATION_ACCURATE)))
        .isInstanceOf(EvidenceException.class)
        .extracting("code").isEqualTo("DECLARATION_REQUIRED");
  }

  @Test
  void approvalRequiresEveryEvidenceItemAccepted() {
    assertThatThrownBy(() -> policy.requireApprovalReady(completeEvidence(PROVIDED)))
        .isInstanceOf(EvidenceException.class)
        .extracting("code").isEqualTo("EVIDENCE_REVIEW_INCOMPLETE");
  }

  @Test
  void approvalRejectsAnIncompleteEvidenceChecklist() {
    var incompleteEvidence = completeEvidence(ACCEPTED).subList(0, 5);

    assertThatThrownBy(() -> policy.requireApprovalReady(incompleteEvidence))
        .isInstanceOf(EvidenceException.class)
        .extracting("code").isEqualTo("EVIDENCE_REVIEW_INCOMPLETE");
  }

  @Test
  void evidenceRecordsRejectMissingRequiredIdentifiers() {
    assertThatThrownBy(() -> new ApplicationEvidence(null, UUID.randomUUID(), BRIDE_IDENTITY,
        "document.pdf", "reference", PROVIDED, null, 1, NOW, NOW))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new ApplicationDeclaration(null, INFORMATION_ACCURATE,
        UUID.randomUUID(), NOW, 1))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void evidenceRecordsRequirePositiveVersions() {
    assertThatThrownBy(() -> evidence("document.pdf", 0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> evidence("document.pdf", -1))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new ApplicationDeclaration(UUID.randomUUID(), INFORMATION_ACCURATE,
        UUID.randomUUID(), NOW, 0)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new ApplicationDeclaration(UUID.randomUUID(), INFORMATION_ACCURATE,
        UUID.randomUUID(), NOW, -1)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void specializedExceptionsExposeStableErrorCodes() {
    assertThat(new StaleEvidenceVersionException().code()).isEqualTo("STALE_EVIDENCE_VERSION");
    assertThat(new ApplicationStateConflictException().code())
        .isEqualTo("APPLICATION_STATE_CONFLICT");
  }

  private void assertInvalidFilename(String filename) {
    assertThatThrownBy(() -> policy.safeFilename(filename))
        .isInstanceOf(EvidenceException.class)
        .extracting("code").isEqualTo("EVIDENCE_METADATA_INVALID");
  }

  private void assertInvalidEvidenceFilename(String filename) {
    assertThatThrownBy(() -> evidence(filename, 1))
        .isInstanceOf(EvidenceException.class)
        .extracting("code").isEqualTo("EVIDENCE_METADATA_INVALID");
  }

  private List<ApplicationEvidence> completeEvidence(EvidenceStatus status) {
    var applicationId = UUID.fromString("00000000-0000-0000-0000-000000000001");
    return EvidenceType.required().stream()
        .map(type -> new ApplicationEvidence(UUID.randomUUID(), applicationId, type,
            "document.pdf", "reference", status, null, 1, NOW, NOW))
        .toList();
  }

  private ApplicationEvidence evidence(String filename, long version) {
    return new ApplicationEvidence(UUID.randomUUID(), UUID.randomUUID(), BRIDE_IDENTITY,
        filename, "reference", PROVIDED, null, version, NOW, NOW);
  }
}
