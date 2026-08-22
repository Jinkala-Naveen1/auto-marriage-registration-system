package com.automarriage.evidence;

import java.util.Set;

public enum EvidenceType {
  BRIDE_IDENTITY,
  GROOM_IDENTITY,
  BRIDE_AGE_PROOF,
  GROOM_AGE_PROOF,
  ADDRESS_PROOF,
  MARRIAGE_EVIDENCE;

  private static final Set<EvidenceType> REQUIRED = Set.of(values());

  public static Set<EvidenceType> required() {
    return REQUIRED;
  }
}
