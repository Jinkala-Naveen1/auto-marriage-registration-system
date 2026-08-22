package com.automarriage.draft;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.metadata.ConstraintDescriptor;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;

@Service
public final class DraftValidationService {
  private static final Comparator<DraftViolation> BY_FIELD_THEN_CODE = Comparator
      .comparing(DraftViolation::field)
      .thenComparing(DraftViolation::code);

  private final Clock clock;
  private final Validator validator;

  public DraftValidationService() {
    this(Clock.systemUTC());
  }

  public DraftValidationService(Clock clock) {
    this(clock, Validation.buildDefaultValidatorFactory().getValidator());
  }

  DraftValidationService(Clock clock, Validator validator) {
    this.clock = Objects.requireNonNull(clock, "clock");
    this.validator = Objects.requireNonNull(validator, "validator");
  }

  public List<DraftViolation> validate(ApplicationDraft draft) {
    Objects.requireNonNull(draft, "draft");
    var violations = new ArrayList<DraftViolation>();
    validator.validate(draft).forEach(violation -> violations.add(new DraftViolation(
        codeFor(violation.getConstraintDescriptor()), violation.getPropertyPath().toString(),
        violation.getMessage())));

    addDateViolations(violations, draft.bride(), "bride.dateOfBirth", draft.marriage());
    addDateViolations(violations, draft.groom(), "groom.dateOfBirth", draft.marriage());
    if (sameNonBlankIdentity(draft.bride(), draft.groom())) {
      violations.add(new DraftViolation("PARTIES_NOT_DISTINCT", "groom.identity",
          "Bride and groom identity metadata must differ"));
    }
    return violations.stream().sorted(BY_FIELD_THEN_CODE).toList();
  }

  public List<DraftViolation> validateForSave(ApplicationDraft draft) {
    var completed = draft.progress().completedSections();
    return validate(draft).stream().filter(violation -> {
      var section = sectionFor(violation.field());
      if (section != null && completed.contains(section)) return true;
      if (violation.code().equals("NOT_BLANK") || violation.code().equals("NOT_NULL")) return false;
      return !violation.code().equals("PATTERN") || !blankMobile(draft, violation.field());
    }).toList();
  }

  private DraftSection sectionFor(String field) {
    if (field.startsWith("application")) return DraftSection.APPLICATION;
    if (field.startsWith("bride")) return DraftSection.BRIDE;
    if (field.startsWith("groom")) return DraftSection.GROOM;
    if (field.startsWith("marriage")) return DraftSection.MARRIAGE;
    if (field.startsWith("witnesses")) return DraftSection.WITNESSES;
    return null;
  }

  private boolean blankMobile(ApplicationDraft draft, String field) {
    if (field.equals("bride.mobileNumber")) return draft.bride() == null || !isNonBlank(draft.bride().mobileNumber());
    if (field.equals("groom.mobileNumber")) return draft.groom() == null || !isNonBlank(draft.groom().mobileNumber());
    if (field.startsWith("witnesses[") && field.endsWith("].mobileNumber")) {
      int end = field.indexOf(']');
      try {
        int index = Integer.parseInt(field.substring("witnesses[".length(), end));
        return index >= draft.witnesses().size() || !isNonBlank(draft.witnesses().get(index).mobileNumber());
      } catch (NumberFormatException ignored) { return false; }
    }
    return false;
  }

  private void addDateViolations(List<DraftViolation> violations, PartyDraft party, String path,
      MarriageDetailsDraft marriage) {
    if (party == null || party.dateOfBirth() == null) {
      return;
    }
    LocalDate birthDate = party.dateOfBirth();
    if (birthDate.isAfter(LocalDate.now(clock))) {
      violations.add(new DraftViolation("DATE_IN_FUTURE", path, "Date of birth cannot be in the future"));
    }
    if (marriage != null && marriage.marriageDate() != null && marriage.marriageDate().isBefore(birthDate)) {
      violations.add(new DraftViolation("MARRIAGE_BEFORE_BIRTH", path,
          "Marriage date cannot precede date of birth"));
    }
  }

  private boolean sameNonBlankIdentity(PartyDraft bride, PartyDraft groom) {
    if (bride == null || groom == null || bride.identity() == null || groom.identity() == null) {
      return false;
    }
    var brideIdentity = bride.identity();
    var groomIdentity = groom.identity();
    return isNonBlank(brideIdentity.type()) && isNonBlank(brideIdentity.value())
        && brideIdentity.type().equals(groomIdentity.type()) && brideIdentity.value().equals(groomIdentity.value());
  }

  private boolean isNonBlank(String value) {
    return value != null && !value.isBlank();
  }

  private String codeFor(ConstraintDescriptor<?> descriptor) {
    return switch (descriptor.getAnnotation().annotationType().getSimpleName()) {
      case "NotBlank" -> "NOT_BLANK";
      case "NotNull" -> "NOT_NULL";
      default -> descriptor.getAnnotation().annotationType().getSimpleName().toUpperCase();
    };
  }
}
