package com.automarriage.ocr;

public record ExtractedField(
    String value,
    String sourceText,
    double confidence,
    ExtractedFieldStatus status,
    String warning) {

  public static ExtractedField recognized(String value, String source, double confidence) {
    return new ExtractedField(value, source, confidence, ExtractedFieldStatus.RECOGNIZED, null);
  }

  public static ExtractedField uncertain(String source, double confidence, String warning) {
    return new ExtractedField(null, source, confidence, ExtractedFieldStatus.UNCERTAIN, warning);
  }

  public static ExtractedField missing() {
    return new ExtractedField(null, null, 0, ExtractedFieldStatus.MISSING, "FIELD_MISSING");
  }

  public ExtractedField conflicting(String warning) {
    return new ExtractedField(value, sourceText, confidence, ExtractedFieldStatus.CONFLICTING, warning);
  }
}
