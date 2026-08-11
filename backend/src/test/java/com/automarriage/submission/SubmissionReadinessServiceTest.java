package com.automarriage.submission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;

import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.DraftProgress;
import com.automarriage.draft.DraftValidationService;
import com.automarriage.draft.MarriageDetailsDraft;
import com.automarriage.draft.PartyDraft;
import com.automarriage.draft.WitnessDraft;
import com.automarriage.evidence.ApplicationDeclaration;
import com.automarriage.evidence.ApplicationEvidence;
import com.automarriage.evidence.DeclarationType;
import com.automarriage.evidence.EvidenceStatus;
import com.automarriage.evidence.EvidenceType;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SubmissionReadinessServiceTest {
  private SubmissionReadinessService service;

  @BeforeEach
  void setUp() {
    var clock = Clock.fixed(Instant.parse("2026-08-09T00:00:00Z"), ZoneOffset.UTC);
    service = new SubmissionReadinessService(new DraftValidationService(clock));
  }

  @Test
  void incompleteDraftReturnsStableSortedSubmissionViolations() {
    assertThat(service.evaluate(ApplicationDraft.empty()))
        .extracting(SubmissionViolation::code, SubmissionViolation::field)
        .containsExactly(
            tuple("REQUIRED_FOR_SUBMISSION", "bride.dateOfBirth"),
            tuple("REQUIRED_FOR_SUBMISSION", "bride.legalName"),
            tuple("REQUIRED_FOR_SUBMISSION", "groom.dateOfBirth"),
            tuple("REQUIRED_FOR_SUBMISSION", "groom.legalName"),
            tuple("REQUIRED_FOR_SUBMISSION", "marriage.marriageDate"),
            tuple("REQUIRED_FOR_SUBMISSION", "marriage.place"),
            tuple("REQUIRED_FOR_SUBMISSION", "marriage.venue"),
            tuple("WITNESS_COUNT_OUT_OF_RANGE", "witnesses"));
  }

  @Test
  void eighteenthBirthdayIsReadyButOneDayYoungerIsNot() {
    var marriageDate = LocalDate.of(2026, 8, 9);
    assertThat(service.evaluate(completeDraft(
        marriageDate.minusYears(18), marriageDate.minusYears(20), marriageDate))).isEmpty();

    assertThat(service.evaluate(completeDraft(
        marriageDate.minusYears(18).plusDays(1), marriageDate.minusYears(20), marriageDate)))
        .extracting(SubmissionViolation::code, SubmissionViolation::field)
        .containsExactly(tuple("PARTY_UNDER_MINIMUM_AGE", "bride.dateOfBirth"));
  }

  @Test
  void everyWitnessRequiresALegalName() {
    var marriageDate = LocalDate.of(2026, 8, 9);
    var draft = new ApplicationDraft(1, null,
        party("Bride", marriageDate.minusYears(20)), party("Groom", marriageDate.minusYears(20)),
        new MarriageDetailsDraft(marriageDate, "Hyderabad", "Hall", null, null),
        List.of(witness("Witness One"), witness(" ")), DraftProgress.empty());

    assertThat(service.evaluate(draft))
        .extracting(SubmissionViolation::code, SubmissionViolation::field)
        .containsExactly(
            tuple("NOT_BLANK", "witnesses[1].legalName"),
            tuple("REQUIRED_FOR_SUBMISSION", "witnesses[1].legalName"));
  }

  @Test
  void requireReadyExposesAnImmutableSortedViolationList() {
    assertThatThrownBy(() -> service.requireReady(ApplicationDraft.empty()))
        .isInstanceOf(SubmissionNotReadyException.class)
        .satisfies(error -> {
          var exception = (SubmissionNotReadyException) error;
          assertThat(exception.getMessage()).isEqualTo("Application is not ready for submission");
          assertThatThrownBy(() -> exception.violations().add(
              new SubmissionViolation("X", "x", "x")))
              .isInstanceOf(UnsupportedOperationException.class);
        });
  }

  @Test
  void submissionRequiresEachEvidenceAndDeclarationTypeInStableOrder() {
    var error = org.assertj.core.api.Assertions.catchThrowable(() -> service.requireReady(
        completeDraft(LocalDate.of(2000, 1, 1), LocalDate.of(1999, 1, 1), LocalDate.of(2026, 8, 9)),
        List.of(), List.of()));

    assertThat(error).isInstanceOf(SubmissionNotReadyException.class);
    assertThat(((SubmissionNotReadyException) error).violations())
        .extracting(SubmissionViolation::code, SubmissionViolation::field)
        .containsExactly(
            tuple("DECLARATION_REQUIRED", "declarations.BOTH_PARTIES_CONSENT"),
            tuple("DECLARATION_REQUIRED", "declarations.INFORMATION_ACCURATE"),
            tuple("EVIDENCE_REQUIRED", "evidence.ADDRESS_PROOF"),
            tuple("EVIDENCE_REQUIRED", "evidence.BRIDE_AGE_PROOF"),
            tuple("EVIDENCE_REQUIRED", "evidence.BRIDE_IDENTITY"),
            tuple("EVIDENCE_REQUIRED", "evidence.GROOM_AGE_PROOF"),
            tuple("EVIDENCE_REQUIRED", "evidence.GROOM_IDENTITY"),
            tuple("EVIDENCE_REQUIRED", "evidence.MARRIAGE_EVIDENCE"));
  }

  @Test
  void submissionDoesNotRequireRegistrarEvidenceAcceptance() {
    var draft = completeDraft(LocalDate.of(2000, 1, 1), LocalDate.of(1999, 1, 1),
        LocalDate.of(2026, 8, 9));

    service.requireReady(draft, providedEvidence(), acceptedDeclarations());
  }

  private ApplicationDraft completeDraft(LocalDate brideBirthDate, LocalDate groomBirthDate,
      LocalDate marriageDate) {
    return new ApplicationDraft(1, null, party("Bride", brideBirthDate), party("Groom", groomBirthDate),
        new MarriageDetailsDraft(marriageDate, "Hyderabad", "Hall", null, null),
        List.of(witness("Witness One"), witness("Witness Two")), DraftProgress.empty());
  }

  private PartyDraft party(String name, LocalDate birthDate) {
    return new PartyDraft(name, birthDate, null, null, null);
  }

  private WitnessDraft witness(String name) {
    return new WitnessDraft(UUID.randomUUID(), name, null, null, null);
  }

  private List<ApplicationEvidence> providedEvidence() {
    return java.util.Arrays.stream(EvidenceType.values()).map(type -> new ApplicationEvidence(
        UUID.randomUUID(), UUID.randomUUID(), type, type.name().toLowerCase() + ".pdf", "reference",
        EvidenceStatus.PROVIDED, null, 1, Instant.EPOCH, Instant.EPOCH)).toList();
  }

  private List<ApplicationDeclaration> acceptedDeclarations() {
    return java.util.Arrays.stream(DeclarationType.values()).map(type -> new ApplicationDeclaration(
        UUID.randomUUID(), type, UUID.randomUUID(), Instant.EPOCH, 1)).toList();
  }
}
