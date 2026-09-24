package com.automarriage.evidence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EvidenceRepository {
  void lockApplication(UUID applicationId);

  List<ApplicationEvidence> findAll(UUID applicationId);

  Optional<ApplicationEvidence> find(UUID applicationId, EvidenceType type);

  ApplicationEvidence store(UUID applicationId, EvidenceType type, String filename, String publicReference,
      String storageReference, String sha256, String detectedMediaType, long sizeBytes,
      long expectedVersion, Instant now);

  ApplicationEvidence delete(UUID applicationId, EvidenceType type, long expectedVersion);

  ApplicationEvidence provide(UUID applicationId, EvidenceType type, String filename, String reference,
      long expectedVersion, Instant now);

  ApplicationEvidence review(UUID applicationId, EvidenceType type, EvidenceStatus target, String note,
      long expectedVersion, Instant now);

  ApplicationEvidence updateProcessingStatus(
      UUID applicationId, EvidenceType type, String processingStatus, UUID ocrResultId);
}
