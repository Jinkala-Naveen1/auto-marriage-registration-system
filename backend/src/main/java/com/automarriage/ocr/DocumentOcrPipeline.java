package com.automarriage.ocr;

public interface DocumentOcrPipeline {
  OcrPipelineResult extract(OcrDocumentKind kind, StoredDocument document);
}
