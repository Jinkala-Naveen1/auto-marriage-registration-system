package com.automarriage.ocr;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class OcrTextFields {
  private static final DateTimeFormatter LONG_DATE = new DateTimeFormatterBuilder().parseCaseInsensitive()
      .appendPattern("d MMMM uuuu").toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);
  private static final DateTimeFormatter CLOCK = new DateTimeFormatterBuilder().parseCaseInsensitive()
      .appendPattern("h:mm a").toFormatter(Locale.ENGLISH);

  private OcrTextFields() {}

  static Map<String, String> labels(String text) {
    Map<String, String> labels = new LinkedHashMap<>();
    String active = null;
    for (String raw : text.lines().toList()) {
      String line = whitespace(raw);
      if (line.isEmpty()) continue;
      int colon = line.indexOf(':');
      if (colon > 0) {
        active = line.substring(0, colon).strip().toLowerCase(Locale.ROOT);
        labels.put(active, line.substring(colon + 1).strip());
      } else if ("address".equals(active) && !isFooter(line)) {
        labels.computeIfPresent(active, (key, value) -> whitespace(value + " " + line));
      } else {
        active = null;
      }
    }
    return labels;
  }

  static ExtractedField text(Map<String, String> labels, String label, double confidence) {
    String source = labels.get(label);
    return source == null || source.isBlank() ? ExtractedField.missing()
        : ExtractedField.recognized(whitespace(source), source, confidence);
  }

  static ExtractedField date(Map<String, String> labels, String label, double confidence) {
    String source = labels.get(label);
    if (source == null || source.isBlank()) return ExtractedField.missing();
    try { return ExtractedField.recognized(LocalDate.parse(source, LONG_DATE).toString(), source, confidence); }
    catch (RuntimeException invalid) { return ExtractedField.uncertain(source, confidence, "DATE_UNRECOGNIZED"); }
  }

  static ExtractedField time(Map<String, String> labels, String label, double confidence) {
    String source = labels.get(label);
    if (source == null || source.isBlank()) return ExtractedField.missing();
    try { return ExtractedField.recognized(LocalTime.parse(source, CLOCK).toString(), source, confidence); }
    catch (RuntimeException invalid) { return ExtractedField.uncertain(source, confidence, "TIME_UNRECOGNIZED"); }
  }

  static String whitespace(String value) { return value == null ? "" : value.strip().replaceAll("\\s+", " "); }

  static List<String> meaningfulLines(String text) {
    List<String> result = new ArrayList<>();
    text.lines().map(OcrTextFields::whitespace).filter(line -> !line.isEmpty()).forEach(result::add);
    return result;
  }

  private static boolean isFooter(String line) {
    String upper = line.toUpperCase(Locale.ROOT);
    return upper.contains("SYNTHETIC DATA") || upper.contains("DEMO") || upper.contains("TEST FIXTURE");
  }
}
