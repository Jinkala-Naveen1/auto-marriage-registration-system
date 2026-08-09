package com.automarriage.draft;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DraftValidationServiceTest {
  private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-08-09T00:00:00Z"), ZoneOffset.UTC);

  private DraftValidationService service;

  @BeforeEach
  void setUp() {
    service = new DraftValidationService(CLOCK);
  }

  @Test
  void emptyDraftUsesCurrentSchemaAndPermitsAllIncompleteSections() {
    var draft = ApplicationDraft.empty();

    assertThat(draft.schemaVersion()).isEqualTo(1);
    assertThat(ApplicationDraft.CURRENT_SCHEMA_VERSION).isEqualTo(1);
    assertThat(draft.application()).isNull();
    assertThat(draft.bride()).isNull();
    assertThat(draft.groom()).isNull();
    assertThat(draft.marriage()).isNull();
    assertThat(draft.witnesses()).isEmpty();
    assertThat(draft.progress()).isEqualTo(DraftProgress.empty());
    assertThat(service.validate(draft)).isEmpty();
  }

  @Test
  void futureBrideBirthDateIsRejectedWithStableViolation() {
    var bride = new PartyDraft("Lakshmi", LocalDate.of(2026, 8, 10), null, null, null);
    var draft = new ApplicationDraft(1, null, bride, null, null, List.of(), DraftProgress.empty());

    assertThat(service.validate(draft)).containsExactly(
        new DraftViolation("DATE_IN_FUTURE", "bride.dateOfBirth", "Date of birth cannot be in the future"));
  }

  @Test
  void marriageBeforeAvailableBirthDatesIsRejectedAtEachApplicableDatePath() {
    var bride = new PartyDraft("Sita", LocalDate.of(2000, 1, 1), null, null, null);
    var groom = new PartyDraft("Ram", LocalDate.of(1999, 1, 1), null, null, null);
    var marriage = new MarriageDetailsDraft(LocalDate.of(1998, 1, 1), null, null, null, null);
    var draft = new ApplicationDraft(1, null, bride, groom, marriage, List.of(), DraftProgress.empty());

    assertThat(service.validate(draft)).extracting(DraftViolation::code, DraftViolation::field,
            DraftViolation::message)
        .containsExactly(
            tuple("MARRIAGE_BEFORE_BIRTH", "bride.dateOfBirth",
                "Marriage date cannot precede date of birth"),
            tuple("MARRIAGE_BEFORE_BIRTH", "groom.dateOfBirth",
                "Marriage date cannot precede date of birth"));
  }

  @Test
  void equalNonblankBrideAndGroomIdentityIsRejected() {
    var identity = new IdentityMetadataDraft("AADHAAR_LAST4", "1234");
    var bride = new PartyDraft("Sita", null, null, identity, null);
    var groom = new PartyDraft("Ram", null, null, identity, null);
    var draft = new ApplicationDraft(1, null, bride, groom, null, List.of(), DraftProgress.empty());

    assertThat(service.validate(draft)).containsExactly(
        new DraftViolation("PARTIES_NOT_DISTINCT", "groom.identity",
            "Bride and groom identity metadata must differ"));
  }

  @Test
  void combinesSortedJakartaAndCrossFieldViolations() {
    var address = new AddressDraft("x".repeat(301), null, null, null, "1".repeat(13));
    var bride = new PartyDraft(" ", LocalDate.of(2026, 8, 10), "123", null, address);
    var draft = new ApplicationDraft(1, null, bride, null, null, List.of(), DraftProgress.empty());

    assertThat(service.validate(draft)).extracting(DraftViolation::field, DraftViolation::code)
        .containsExactly(
            tuple("bride.address.line1", "SIZE"),
            tuple("bride.address.postalCode", "SIZE"),
            tuple("bride.dateOfBirth", "DATE_IN_FUTURE"),
            tuple("bride.legalName", "NOT_BLANK"),
            tuple("bride.mobileNumber", "PATTERN"));
  }

  @Test
  void unicodeNamesAndStableWitnessIdsAreValid() {
    var witness = new WitnessDraft(UUID.randomUUID(), "లక్ష్మి देवी", "9876543210",
        new IdentityMetadataDraft("PASSPORT", "AB123456"),
        new AddressDraft("१२ Main सड़क", null, "Hyderabad", "Telangana", "500001"));
    var draft = new ApplicationDraft(1, new ApplicationMetadataDraft("SPECIAL", "TELANGANA", "HYD-01"),
        new PartyDraft("सीता లక్ష్మి", null, null, null, null), null,
        new MarriageDetailsDraft(null, null, null, null, null), List.of(witness),
        new DraftProgress(DraftStep.WITNESSES, Set.of(DraftSection.APPLICATION, DraftSection.BRIDE)));

    assertThat(witness.id()).isInstanceOf(UUID.class);
    assertThat(service.validate(draft)).isEmpty();
  }

  @Test
  void validationExceptionSortsAndExposesAnImmutableViolationList() {
    var exception = new DraftValidationException(List.of(
        new DraftViolation("Z", "groom.mobileNumber", "z"),
        new DraftViolation("A", "bride.legalName", "a")));

    assertThat(exception.violations()).extracting(DraftViolation::field, DraftViolation::code)
        .containsExactly(tuple("bride.legalName", "A"), tuple("groom.mobileNumber", "Z"));
    assertThatThrownBy(() -> exception.violations().add(new DraftViolation("X", "x", "x")))
        .isInstanceOf(UnsupportedOperationException.class);
  }
}
