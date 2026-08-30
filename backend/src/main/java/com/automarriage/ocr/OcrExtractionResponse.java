package com.automarriage.ocr;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record OcrExtractionResponse(
    UUID id, UUID applicationId, OcrDocumentKind documentKind, UUID witnessId,
    String originalFilename, String documentReference, String rawText,
    Map<String, ExtractedField> fields, List<String> warnings,
    OcrExtractionStatus status, Instant createdAt) {
  public static OcrExtractionResponse from(OcrExtraction value) {
    return new OcrExtractionResponse(value.id(), value.applicationId(), value.documentKind(), value.witnessId(),
        value.originalFilename(), value.documentReference(), value.rawText(), value.fields(),
        new ParsedDocument(value.fields()).warnings(), value.status(), value.createdAt());
  }
}
