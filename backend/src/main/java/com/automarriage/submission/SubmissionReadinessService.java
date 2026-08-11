package com.automarriage.submission;

import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.DraftValidationService;
import com.automarriage.draft.MarriageDetailsDraft;
import com.automarriage.draft.PartyDraft;
import com.automarriage.draft.WitnessDraft;
import com.automarriage.evidence.ApplicationDeclaration;
import com.automarriage.evidence.ApplicationEvidence;
import com.automarriage.evidence.DeclarationType;
import com.automarriage.evidence.EvidenceType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;

@Service
public final class SubmissionReadinessService {
  private static final Comparator<SubmissionViolation> ORDER = Comparator
      .comparing(SubmissionViolation::field)
      .thenComparing(SubmissionViolation::code);

  private final DraftValidationService draftValidation;

  public SubmissionReadinessService(DraftValidationService draftValidation) {
    this.draftValidation = Objects.requireNonNull(draftValidation, "draftValidation");
  }

  public List<SubmissionViolation> evaluate(ApplicationDraft draft) {
    Objects.requireNonNull(draft, "draft");
    var violations = new ArrayList<SubmissionViolation>();
    draftValidation.validate(draft).forEach(value -> violations.add(
        new SubmissionViolation(value.code(), value.field(), value.message())));
    requirePartyFields(violations, draft.bride(), "bride");
    requirePartyFields(violations, draft.groom(), "groom");
    requireMarriageFields(violations, draft.marriage());
    requireWitnesses(violations, draft.witnesses());
    requireAdultOnMarriageDate(violations, draft.bride(), "bride", draft.marriage());
    requireAdultOnMarriageDate(violations, draft.groom(), "groom", draft.marriage());
    return sorted(violations);
  }

  public void requireReady(ApplicationDraft draft) {
    var violations = evaluate(draft);
    if (!violations.isEmpty()) {
      throw new SubmissionNotReadyException(violations);
    }
  }

  public void requireReady(
      ApplicationDraft draft,
      Collection<ApplicationEvidence> evidence,
      Collection<ApplicationDeclaration> declarations) {
    var violations = new ArrayList<>(evaluate(draft));
    requireEvidence(violations, evidence);
    requireDeclarations(violations, declarations);
    if (!violations.isEmpty()) {
      throw new SubmissionNotReadyException(sorted(violations));
    }
  }

  private List<SubmissionViolation> sorted(List<SubmissionViolation> violations) {
    return violations.stream().sorted(ORDER).distinct().toList();
  }

  private void requireEvidence(
      List<SubmissionViolation> output, Collection<ApplicationEvidence> evidence) {
    Objects.requireNonNull(evidence, "evidence");
    var present = EnumSet.noneOf(EvidenceType.class);
    for (var item : evidence) {
      present.add(Objects.requireNonNull(item, "evidence item").type());
    }
    for (var type : EvidenceType.values()) {
      if (!present.contains(type)) {
        output.add(new SubmissionViolation("EVIDENCE_REQUIRED", "evidence." + type.name(),
            "Required evidence has not been provided"));
      }
    }
  }

  private void requireDeclarations(
      List<SubmissionViolation> output, Collection<ApplicationDeclaration> declarations) {
    Objects.requireNonNull(declarations, "declarations");
    var accepted = EnumSet.noneOf(DeclarationType.class);
    for (var declaration : declarations) {
      accepted.add(Objects.requireNonNull(declaration, "declaration").type());
    }
    for (var type : DeclarationType.values()) {
      if (!accepted.contains(type)) {
        output.add(new SubmissionViolation("DECLARATION_REQUIRED", "declarations." + type.name(),
            "Required declaration has not been accepted"));
      }
    }
  }

  private void requirePartyFields(List<SubmissionViolation> output, PartyDraft party, String path) {
    if (party == null || isBlank(party.legalName())) {
      addRequired(output, path + ".legalName");
    }
    if (party == null || party.dateOfBirth() == null) {
      addRequired(output, path + ".dateOfBirth");
    }
  }

  private void requireMarriageFields(List<SubmissionViolation> output, MarriageDetailsDraft marriage) {
    if (marriage == null || marriage.marriageDate() == null) {
      addRequired(output, "marriage.marriageDate");
    }
    if (marriage == null || isBlank(marriage.place())) {
      addRequired(output, "marriage.place");
    }
    if (marriage == null || isBlank(marriage.venue())) {
      addRequired(output, "marriage.venue");
    }
  }

  private void requireWitnesses(List<SubmissionViolation> output, List<WitnessDraft> witnesses) {
    if (witnesses.size() < 2) {
      output.add(new SubmissionViolation("WITNESS_COUNT_OUT_OF_RANGE", "witnesses",
          "At least two witnesses are required for submission"));
    }
    for (int index = 0; index < witnesses.size(); index++) {
      if (isBlank(witnesses.get(index).legalName())) {
        addRequired(output, "witnesses[" + index + "].legalName");
      }
    }
  }

  private void requireAdultOnMarriageDate(List<SubmissionViolation> output, PartyDraft party,
      String path, MarriageDetailsDraft marriage) {
    if (party == null || party.dateOfBirth() == null || marriage == null
        || marriage.marriageDate() == null) {
      return;
    }
    if (party.dateOfBirth().plusYears(18).isAfter(marriage.marriageDate())) {
      output.add(new SubmissionViolation("PARTY_UNDER_MINIMUM_AGE", path + ".dateOfBirth",
          "Party must be at least 18 on the marriage date"));
    }
  }

  private void addRequired(List<SubmissionViolation> output, String field) {
    output.add(new SubmissionViolation("REQUIRED_FOR_SUBMISSION", field,
        "Field is required for submission"));
  }

  private boolean isBlank(String value) {
    return value == null || value.isBlank();
  }
}
