package com.automarriage.evidence;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ApplicationDeclaration(
    UUID applicationId,
    DeclarationType type,
    UUID acceptedBy,
    Instant acceptedAt,
    long version) {
  public ApplicationDeclaration {
    Objects.requireNonNull(applicationId, "applicationId");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(acceptedBy, "acceptedBy");
    Objects.requireNonNull(acceptedAt, "acceptedAt");
    if (version <= 0) {
      throw new IllegalArgumentException("version must be positive");
    }
  }
}
