package com.automarriage.draft;

import java.util.Objects;

public record DraftViolation(String code, String field, String message) {
  public DraftViolation {
    Objects.requireNonNull(code, "code");
    Objects.requireNonNull(field, "field");
    Objects.requireNonNull(message, "message");
  }
}
