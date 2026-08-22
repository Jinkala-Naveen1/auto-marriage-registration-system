package com.automarriage.evidence;

import java.util.Objects;

public class EvidenceException extends RuntimeException {
  private final String code;

  public EvidenceException(String code, String message) {
    super(Objects.requireNonNull(message, "message"));
    this.code = Objects.requireNonNull(code, "code");
  }

  public String code() {
    return code;
  }
}
