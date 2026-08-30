package com.automarriage.ocr;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record ParsedDocument(Map<String, ExtractedField> fields, List<String> warnings) {
  public ParsedDocument(Map<String, ExtractedField> fields) {
    this(fields, warningsFrom(fields));
  }

  public ParsedDocument {
    fields = Map.copyOf(new LinkedHashMap<>(fields));
    warnings = List.copyOf(warnings);
  }

  public ExtractedField field(String name) { return fields.getOrDefault(name, ExtractedField.missing()); }
  public String value(String name) { return field(name).value(); }

  private static List<String> warningsFrom(Map<String, ExtractedField> fields) {
    return fields.entrySet().stream().filter(entry -> entry.getValue().warning() != null)
        .map(entry -> entry.getKey() + ":" + entry.getValue().warning()).toList();
  }
}
