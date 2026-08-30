package com.automarriage.ocr;

public interface OcrDocumentParser {
  ParsedDocument parse(String rawText, double engineConfidence);
}
