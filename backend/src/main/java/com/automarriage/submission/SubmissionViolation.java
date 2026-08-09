package com.automarriage.submission;

import java.util.Objects;

public record SubmissionViolation(String code, String field, String message) {
  public SubmissionViolation {
    Objects.requireNonNull(code, "code");
    Objects.requireNonNull(field, "field");
    Objects.requireNonNull(message, "message");
  }
}
