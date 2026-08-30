package com.automarriage.ocr;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record OcrExtraction(
    UUID id, UUID applicationId, UUID ownerId, OcrDocumentKind documentKind, UUID witnessId,
    String originalFilename, String documentReference, String rawText,
    Map<String, ExtractedField> fields, OcrExtractionStatus status,
    String engineVersion, String parserVersion, Instant createdAt, Instant confirmedAt,
    Map<String, String> confirmedValues, Long sourceApplicationVersion,
    Long resultingApplicationVersion) {
  public OcrExtraction { fields = Map.copyOf(fields); }
}
