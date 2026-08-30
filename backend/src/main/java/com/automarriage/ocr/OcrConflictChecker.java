package com.automarriage.ocr;

import java.util.LinkedHashMap;

public final class OcrConflictChecker {
  private OcrConflictChecker() {}

  public static boolean sameName(String left, String right) {
    return OcrTextFields.whitespace(left).equalsIgnoreCase(OcrTextFields.whitespace(right));
  }

  public static ParsedDocument compare(ParsedDocument candidate, String fieldName, String expectedName) {
    ExtractedField field = candidate.field(fieldName);
    if (field.value() == null || expectedName == null || sameName(field.value(), expectedName)) return candidate;
    var fields = new LinkedHashMap<>(candidate.fields());
    fields.put(fieldName, field.conflicting("NAME_CONFLICT"));
    return new ParsedDocument(fields);
  }
}
