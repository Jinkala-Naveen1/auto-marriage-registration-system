package com.automarriage.ocr;

import java.util.LinkedHashMap;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class IdentityDocumentParser implements OcrDocumentParser {
  @Override
  public ParsedDocument parse(String rawText, double confidence) {
    var labels = OcrTextFields.labels(rawText);
    var fields = new LinkedHashMap<String, ExtractedField>();
    fields.put("name", OcrTextFields.text(labels, "name", confidence));
    fields.put("dateOfBirth", OcrTextFields.date(labels, "date of birth", confidence));
    fields.put("gender", gender(labels.get("gender"), confidence));
    fields.put("documentIdentifier", OcrTextFields.text(labels, "test id", confidence));
    fields.put("address", OcrTextFields.text(labels, "address", confidence));
    return new ParsedDocument(fields);
  }

  private static ExtractedField gender(String source, double confidence) {
    if (source == null || source.isBlank()) return ExtractedField.missing();
    String normalized = source.strip().toUpperCase(Locale.ROOT);
    if (!normalized.equals("FEMALE") && !normalized.equals("MALE") && !normalized.equals("OTHER")) {
      return ExtractedField.uncertain(source, confidence, "GENDER_UNRECOGNIZED");
    }
    return ExtractedField.recognized(normalized, source, confidence);
  }
}
