package com.automarriage.ocr;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface OcrExtractionRepository {
  OcrExtraction save(OcrExtraction extraction);
  Optional<OcrExtraction> findOwned(UUID applicationId, UUID ownerId, UUID extractionId);
  boolean markConfirmed(UUID extractionId, UUID applicationId, long sourceVersion, long resultingVersion,
      Map<String, String> confirmedValues, Instant confirmedAt);
}
