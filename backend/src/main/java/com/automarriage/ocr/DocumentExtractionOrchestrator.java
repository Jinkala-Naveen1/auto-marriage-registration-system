package com.automarriage.ocr;

import com.automarriage.evidence.EvidenceRepository;
import com.automarriage.evidence.EvidenceType;
import com.automarriage.storage.DocumentStorage;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class DocumentExtractionOrchestrator {
  private static final Logger LOG = LoggerFactory.getLogger(DocumentExtractionOrchestrator.class);

  private final EvidenceRepository evidence;
  private final DocumentStorage storage;
  private final DocumentExtractionService extraction;
  private final DocumentExtractionRepository results;
  private final Clock clock;

  public DocumentExtractionOrchestrator(
      EvidenceRepository evidence,
      DocumentStorage storage,
      DocumentExtractionService extraction,
      DocumentExtractionRepository results,
      Clock clock) {
    this.evidence = evidence;
    this.storage = storage;
    this.extraction = extraction;
    this.results = results;
    this.clock = clock;
  }

  @Async("ocrExecutor")
  public void runExtraction(UUID applicationId, EvidenceType type, String storageReference, String mediaType) {
    evidence.updateProcessingStatus(applicationId, type, "OCR_PROCESSING", null);
    try {
      byte[] bytes = storage.open(storageReference).readAllBytes();
      ExtractedFields fields = extraction.extract(type, bytes, mediaType);
      UUID resultId = UUID.randomUUID();
      results.save(resultId, applicationId, type, fields, Instant.now(clock));
      evidence.updateProcessingStatus(applicationId, type, "OCR_COMPLETE", resultId);
    } catch (IOException | RuntimeException exception) {
      LOG.warn("Document extraction failed for application {} type {}: {}",
          applicationId, type, exception.getMessage());
      evidence.updateProcessingStatus(applicationId, type, "OCR_FAILED", null);
    }
  }
}
