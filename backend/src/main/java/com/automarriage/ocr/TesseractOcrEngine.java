package com.automarriage.ocr;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class TesseractOcrEngine implements OcrEngine {
  private static final int MAXIMUM_OUTPUT_BYTES = 1_000_000;
  private final OcrProperties properties;
  private final OcrCommandRunner runner;

  @Autowired
  public TesseractOcrEngine(OcrProperties properties) {
    this(properties, command -> runProcess(command, properties));
  }

  TesseractOcrEngine(OcrProperties properties, OcrCommandRunner runner) {
    this.properties = properties;
    this.runner = runner;
  }

  @Override
  public OcrPageResult recognize(Path image) {
    List<String> command = List.of(properties.executable(), image.toString(), "stdout", "-l", "eng", "tsv");
    try {
      OcrCommandResult result = runner.run(command);
      if (result.timedOut()) throw new OcrException("OCR_TIMEOUT", "OCR processing timed out");
      if (result.exitCode() != 0) throw new OcrException("OCR_ENGINE_FAILED", "OCR processing failed");
      return parseTsv(result.output());
    } catch (OcrException failure) {
      throw failure;
    } catch (IOException failure) {
      throw new OcrException("OCR_ENGINE_UNAVAILABLE", "OCR engine is unavailable", failure);
    } catch (InterruptedException failure) {
      Thread.currentThread().interrupt();
      throw new OcrException("OCR_ENGINE_FAILED", "OCR processing was interrupted", failure);
    }
  }

  private static OcrCommandResult runProcess(List<String> command, OcrProperties properties)
      throws IOException, InterruptedException {
    Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    Thread reader = Thread.ofVirtual().start(() -> copyBounded(process, output));
    boolean finished = process.waitFor(properties.processTimeout().toMillis(), TimeUnit.MILLISECONDS);
    if (!finished) process.destroyForcibly();
    reader.join(Math.max(100, properties.processTimeout().toMillis()));
    return new OcrCommandResult(finished ? process.exitValue() : -1,
        output.toString(StandardCharsets.UTF_8), !finished);
  }

  private static void copyBounded(Process process, ByteArrayOutputStream destination) {
    try (var input = process.getInputStream()) {
      byte[] buffer = new byte[8192];
      int total = 0;
      int count;
      while ((count = input.read(buffer)) >= 0 && total < MAXIMUM_OUTPUT_BYTES) {
        int accepted = Math.min(count, MAXIMUM_OUTPUT_BYTES - total);
        destination.write(buffer, 0, accepted);
        total += accepted;
      }
    } catch (IOException ignored) { }
  }

  static OcrPageResult parseTsv(String tsv) {
    Map<String, List<String>> lines = new LinkedHashMap<>();
    double confidenceTotal = 0;
    int confidenceCount = 0;
    for (String row : tsv.lines().skip(1).toList()) {
      String[] columns = row.split("\\t", -1);
      if (columns.length < 12 || columns[11].isBlank()) continue;
      String key = columns[1] + ":" + columns[2] + ":" + columns[3] + ":" + columns[4];
      lines.computeIfAbsent(key, ignored -> new ArrayList<>()).add(columns[11]);
      try {
        double confidence = Double.parseDouble(columns[10]);
        if (confidence >= 0) { confidenceTotal += confidence; confidenceCount++; }
      } catch (NumberFormatException ignored) { }
    }
    String text = lines.values().stream().map(words -> String.join(" ", words))
        .reduce((left, right) -> left + "\n" + right).orElse("");
    double confidence = confidenceCount == 0 ? 0 : confidenceTotal / confidenceCount;
    return new OcrPageResult(text, Math.round(confidence * 100.0) / 100.0);
  }
}
