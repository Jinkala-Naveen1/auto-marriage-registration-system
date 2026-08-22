package com.automarriage.evidence;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface EvidenceRepository {
  void lockApplication(UUID applicationId);

  List<ApplicationEvidence> findAll(UUID applicationId);

  ApplicationEvidence provide(UUID applicationId, EvidenceType type, String filename, String reference,
      long expectedVersion, Instant now);

  ApplicationEvidence review(UUID applicationId, EvidenceType type, EvidenceStatus target, String note,
      long expectedVersion, Instant now);
}
