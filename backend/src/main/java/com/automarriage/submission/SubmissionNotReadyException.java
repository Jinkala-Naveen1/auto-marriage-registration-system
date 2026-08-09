package com.automarriage.submission;

import java.util.Comparator;
import java.util.List;

public final class SubmissionNotReadyException extends RuntimeException {
  private static final Comparator<SubmissionViolation> ORDER = Comparator
      .comparing(SubmissionViolation::field)
      .thenComparing(SubmissionViolation::code);

  private final List<SubmissionViolation> violations;

  public SubmissionNotReadyException(List<SubmissionViolation> violations) {
    super("Application is not ready for submission");
    this.violations = violations.stream().sorted(ORDER).toList();
  }

  public List<SubmissionViolation> violations() {
    return violations;
  }
}
