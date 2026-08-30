package com.automarriage.ocr;

import java.util.Map;

public record ConfirmOcrExtractionRequest(Map<String, String> fields) {
  public ConfirmOcrExtractionRequest { fields = fields == null ? Map.of() : Map.copyOf(fields); }
}
