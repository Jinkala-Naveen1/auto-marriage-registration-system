package com.automarriage.evidence;

import java.util.Set;

public enum DeclarationType {
  INFORMATION_ACCURATE,
  BOTH_PARTIES_CONSENT;

  private static final Set<DeclarationType> REQUIRED = Set.of(values());

  public static Set<DeclarationType> required() {
    return REQUIRED;
  }
}
