package com.automarriage.ocr;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class LocalDocumentOcrPipeline implements DocumentOcrPipeline {
  private final DocumentPageRenderer renderer;
  private final OcrEngine engine;
  private final IdentityDocumentParser identityParser;
  private final WeddingCardParser weddingParser;

  public LocalDocumentOcrPipeline(DocumentPageRenderer renderer, OcrEngine engine,
      IdentityDocumentParser identityParser, WeddingCardParser weddingParser) {
    this.renderer = renderer;
    this.engine = engine;
    this.identityParser = identityParser;
    this.weddingParser = weddingParser;
  }

  @Override public OcrPipelineResult extract(OcrDocumentKind kind, StoredDocument document) {
    Path work = null;
    try {
      work = Files.createTempDirectory("amrs-ocr-");
      List<OcrPageResult> results = new ArrayList<>();
      for (Path page : renderer.render(document.path(), work)) results.add(engine.recognize(page));
      String raw = results.stream().map(OcrPageResult::text).reduce((a, b) -> a + "\n" + b).orElse("");
      double confidence = results.stream().mapToDouble(OcrPageResult::confidence).average().orElse(0);
      OcrDocumentParser parser = kind == OcrDocumentKind.WEDDING_CARD ? weddingParser : identityParser;
      return new OcrPipelineResult(raw, confidence, parser.parse(raw, confidence),
          "tesseract-eng", "v1");
    } catch (IOException failure) {
      throw new OcrException("OCR_PROCESSING_FAILED", "OCR working directory could not be created", failure);
    } finally {
      deleteTree(work);
    }
  }

  private static void deleteTree(Path root) {
    if (root == null) return;
    try (var paths = Files.walk(root)) {
      paths.sorted(Comparator.reverseOrder()).forEach(path -> {
        try { Files.deleteIfExists(path); } catch (IOException ignored) { }
      });
    } catch (IOException ignored) { }
  }
}
