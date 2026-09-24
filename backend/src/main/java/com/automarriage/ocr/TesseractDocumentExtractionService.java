package com.automarriage.ocr;

import com.automarriage.evidence.EvidenceType;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs OCR by shelling out to the {@code tesseract} CLI rather than binding its native library
 * in-process (e.g. via Tess4J/JNA). A crash or hang inside Tesseract's native code then only kills
 * this child process, not the whole backend JVM serving every other request.
 */
public final class TesseractDocumentExtractionService implements DocumentExtractionService {
  private static final Logger LOG = LoggerFactory.getLogger(TesseractDocumentExtractionService.class);
  private static final Duration TIMEOUT = Duration.ofSeconds(20);

  private final String tesseractCommand;

  public TesseractDocumentExtractionService(String tesseractCommand) {
    this.tesseractCommand = tesseractCommand == null || tesseractCommand.isBlank() ? "tesseract" : tesseractCommand;
  }

  @Override
  public ExtractedFields extract(EvidenceType type, byte[] imageBytes, String mediaType) {
    if (mediaType == null || !mediaType.startsWith("image/")) {
      return ExtractedFields.empty();
    }
    Path inputFile = null;
    Path outputBase = null;
    try {
      BufferedImage source = ImageIO.read(new ByteArrayInputStream(imageBytes));
      if (source == null) {
        return ExtractedFields.empty();
      }
      inputFile = Files.createTempFile("ocr-input-", ".png");
      ImageIO.write(preprocess(source), "png", inputFile.toFile());
      outputBase = Files.createTempFile("ocr-output-", "");
      Files.deleteIfExists(outputBase);

      String text = runTesseract(inputFile, outputBase, type);
      return text == null ? ExtractedFields.empty() : OcrTextParser.parse(type, text);
    } catch (IOException | RuntimeException exception) {
      LOG.warn("OCR extraction failed for evidence type {}: {}", type, exception.getMessage());
      return ExtractedFields.empty();
    } finally {
      deleteQuietly(inputFile);
      deleteQuietly(outputBase == null ? null : Path.of(outputBase + ".txt"));
    }
  }

  private String runTesseract(Path inputFile, Path outputBase, EvidenceType type) throws IOException {
    ProcessBuilder builder = new ProcessBuilder(
        tesseractCommand, inputFile.toString(), outputBase.toString(), "-l", "eng");
    builder.redirectErrorStream(true);
    Process process;
    try {
      process = builder.start();
    } catch (IOException exception) {
      LOG.warn("Could not start tesseract for evidence type {}: {}", type, exception.getMessage());
      return null;
    }
    String log = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    boolean finished;
    try {
      finished = process.waitFor(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      process.destroyForcibly();
      return null;
    }
    if (!finished) {
      process.destroyForcibly();
      LOG.warn("Tesseract timed out for evidence type {}", type);
      return null;
    }
    if (process.exitValue() != 0) {
      LOG.warn("Tesseract exited {} for evidence type {}: {}", process.exitValue(), type, log);
      return null;
    }
    Path textFile = Path.of(outputBase + ".txt");
    return Files.exists(textFile) ? Files.readString(textFile, StandardCharsets.UTF_8) : null;
  }

  private static void deleteQuietly(Path path) {
    if (path == null) {
      return;
    }
    try {
      Files.deleteIfExists(path);
    } catch (IOException ignored) {
      // Best-effort temp file cleanup; a leftover file is harmless.
    }
  }

  private static BufferedImage preprocess(BufferedImage source) {
    BufferedImage grayscale = new BufferedImage(
        source.getWidth(), source.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
    grayscale.getGraphics().drawImage(source, 0, 0, null);
    stretchContrast(grayscale);
    return grayscale;
  }

  private static void stretchContrast(BufferedImage grayscale) {
    int width = grayscale.getWidth();
    int height = grayscale.getHeight();
    int min = 255;
    int max = 0;
    for (int y = 0; y < height; y++) {
      for (int x = 0; x < width; x++) {
        int value = grayscale.getRaster().getSample(x, y, 0);
        min = Math.min(min, value);
        max = Math.max(max, value);
      }
    }
    int range = max - min;
    if (range <= 0) {
      return;
    }
    for (int y = 0; y < height; y++) {
      for (int x = 0; x < width; x++) {
        int value = grayscale.getRaster().getSample(x, y, 0);
        int stretched = (value - min) * 255 / range;
        grayscale.getRaster().setSample(x, y, 0, stretched);
      }
    }
  }
}
