package com.automarriage.evidence;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ApplicationEvidence(
    UUID id,
    UUID applicationId,
    EvidenceType type,
    String originalFilename,
    String reference,
    EvidenceStatus status,
    String registrarNote,
    long version,
    Instant createdAt,
    Instant updatedAt) {
  public ApplicationEvidence {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(applicationId, "applicationId");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(originalFilename, "originalFilename");
    Objects.requireNonNull(reference, "reference");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(createdAt, "createdAt");
    Objects.requireNonNull(updatedAt, "updatedAt");
  }
}
