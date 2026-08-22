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
    Instant updatedAt,
    String storageReference,
    String sha256,
    String detectedMediaType,
    Long sizeBytes,
    String processingStatus) {
  public ApplicationEvidence(UUID id, UUID applicationId, EvidenceType type, String originalFilename,
      String reference, EvidenceStatus status, String registrarNote, long version, Instant createdAt,
      Instant updatedAt) {
    this(id, applicationId, type, originalFilename, reference, status, registrarNote, version,
        createdAt, updatedAt, null, null, null, null, "METADATA_ONLY");
  }
  public ApplicationEvidence {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(applicationId, "applicationId");
    Objects.requireNonNull(type, "type");
    originalFilename = EvidencePolicy.safeFilename(originalFilename);
    Objects.requireNonNull(reference, "reference");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(createdAt, "createdAt");
    Objects.requireNonNull(updatedAt, "updatedAt");
    if (version <= 0) {
      throw new IllegalArgumentException("version must be positive");
    }
  }
}
