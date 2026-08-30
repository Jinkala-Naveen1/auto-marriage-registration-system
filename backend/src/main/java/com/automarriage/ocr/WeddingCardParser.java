package com.automarriage.ocr;

import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class WeddingCardParser implements OcrDocumentParser {
  @Override
  public ParsedDocument parse(String rawText, double confidence) {
    var labels = OcrTextFields.labels(rawText);
    List<String> lines = OcrTextFields.meaningfulLines(rawText);
    String bride = null;
    String groom = null;
    for (int index = 1; index + 1 < lines.size(); index++) {
      if (lines.get(index).equals("&")) {
        bride = lines.get(index - 1);
        groom = lines.get(index + 1);
        break;
      }
    }
    var fields = new LinkedHashMap<String, ExtractedField>();
    fields.put("brideName", name(bride, confidence));
    fields.put("groomName", name(groom, confidence));
    fields.put("weddingDate", OcrTextFields.date(labels, "wedding date", confidence));
    fields.put("weddingTime", OcrTextFields.time(labels, "time", confidence));
    fields.put("venue", OcrTextFields.text(labels, "venue", confidence));
    fields.put("place", OcrTextFields.text(labels, "place", confidence));
    return new ParsedDocument(fields);
  }

  private static ExtractedField name(String source, double confidence) {
    return source == null || source.isBlank() ? ExtractedField.missing()
        : ExtractedField.recognized(OcrTextFields.whitespace(source), source, confidence);
  }
}
