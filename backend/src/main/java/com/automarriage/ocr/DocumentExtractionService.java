package com.automarriage.ocr;

import com.automarriage.evidence.EvidenceType;

public interface DocumentExtractionService {
  ExtractedFields extract(EvidenceType type, byte[] imageBytes, String mediaType);
}
