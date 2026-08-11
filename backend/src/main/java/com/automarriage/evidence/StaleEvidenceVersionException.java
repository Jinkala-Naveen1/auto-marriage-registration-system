package com.automarriage.evidence;

public final class StaleEvidenceVersionException extends EvidenceException {
  public StaleEvidenceVersionException() {
    super("STALE_EVIDENCE_VERSION", "Evidence was modified by another request");
  }
}
