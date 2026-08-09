package com.automarriage.draft;

public final class DraftSchemaCompatibilityException extends RuntimeException {
  public DraftSchemaCompatibilityException(String message) {
    super(message);
  }

  public DraftSchemaCompatibilityException(String message, Throwable cause) {
    super(message, cause);
  }
}
