package com.automarriage.draft;

import java.util.Comparator;
import java.util.List;

public final class DraftValidationException extends RuntimeException {
  private static final Comparator<DraftViolation> BY_FIELD_THEN_CODE = Comparator
      .comparing(DraftViolation::field)
      .thenComparing(DraftViolation::code);

  private final List<DraftViolation> violations;

  public DraftValidationException(List<DraftViolation> violations) {
    super("Draft contains invalid values");
    this.violations = violations.stream().sorted(BY_FIELD_THEN_CODE).toList();
  }

  public List<DraftViolation> violations() {
    return violations;
  }
}
