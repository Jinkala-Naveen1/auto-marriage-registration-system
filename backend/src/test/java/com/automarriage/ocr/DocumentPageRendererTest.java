package com.automarriage.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DocumentPageRendererTest {
  @TempDir Path temporaryDirectory;
  private DocumentPageRenderer renderer;

  @BeforeEach void setUp() {
    renderer = new DocumentPageRenderer(new OcrProperties(
        temporaryDirectory, 1024 * 1024, 2, Duration.ofSeconds(5), "tesseract"));
  }

  @Test void normalizesPngToOneOcrPage() throws Exception {
    Path source = temporaryDirectory.resolve("source.png");
    BufferedImage image = new BufferedImage(80, 40, BufferedImage.TYPE_INT_RGB);
    image.setRGB(0, 0, Color.BLACK.getRGB());
    ImageIO.write(image, "png", source.toFile());

    Path work = Files.createDirectory(temporaryDirectory.resolve("work"));
    assertThat(renderer.render(source, work)).singleElement()
        .satisfies(page -> assertThat(ImageIO.read(page.toFile())).isNotNull());
  }

  @Test void rendersEveryAcceptedPdfPageAsPng() throws Exception {
    Path source = temporaryDirectory.resolve("two-pages.pdf");
    try (PDDocument pdf = new PDDocument()) {
      pdf.addPage(new PDPage());
      pdf.addPage(new PDPage());
      pdf.save(source.toFile());
    }

    Path work = Files.createDirectory(temporaryDirectory.resolve("pdf-work"));
    assertThat(renderer.render(source, work)).hasSize(2)
        .allMatch(path -> path.getFileName().toString().endsWith(".png"));
  }

  @Test void rejectsMalformedAndExcessivePageDocuments() throws Exception {
    Path malformed = temporaryDirectory.resolve("fake.png");
    Files.writeString(malformed, "not an image");
    assertCode(() -> renderer.render(malformed, temporaryDirectory.resolve("bad")),
        "OCR_MEDIA_TYPE_UNSUPPORTED");

    Path tooMany = temporaryDirectory.resolve("three-pages.pdf");
    try (PDDocument pdf = new PDDocument()) {
      pdf.addPage(new PDPage()); pdf.addPage(new PDPage()); pdf.addPage(new PDPage());
      pdf.save(tooMany.toFile());
    }
    assertCode(() -> renderer.render(tooMany, temporaryDirectory.resolve("many")),
        "OCR_PDF_PAGE_LIMIT");
  }

  private static void assertCode(ThrowingAction action, String expected) {
    assertThatThrownBy(action::run).isInstanceOfSatisfying(OcrException.class,
        error -> assertThat(error.code()).isEqualTo(expected));
  }

  @FunctionalInterface private interface ThrowingAction { void run() throws Exception; }
}
