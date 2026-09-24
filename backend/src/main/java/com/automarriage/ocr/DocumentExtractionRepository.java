package com.automarriage.ocr;

import com.automarriage.evidence.EvidenceType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface DocumentExtractionRepository {
  void save(UUID id, UUID applicationId, EvidenceType type, ExtractedFields fields, Instant createdAt);

  Optional<StoredExtraction> find(UUID applicationId, EvidenceType type);
}
