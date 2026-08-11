package com.automarriage.evidence;

public final class ApplicationStateConflictException extends EvidenceException {
  public ApplicationStateConflictException() {
    super("APPLICATION_STATE_CONFLICT", "Application state does not allow this evidence operation");
  }
}
