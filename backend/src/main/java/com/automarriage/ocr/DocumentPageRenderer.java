package com.automarriage.ocr;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.springframework.stereotype.Component;

@Component
public class DocumentPageRenderer {
  private static final byte[] PDF_SIGNATURE = {'%', 'P', 'D', 'F', '-'};
  private final OcrProperties properties;

  public DocumentPageRenderer(OcrProperties properties) { this.properties = properties; }

  public List<Path> render(Path source, Path workDirectory) {
    try {
      Files.createDirectories(workDirectory);
      byte[] header = readHeader(source, 8);
      if (startsWith(header, PDF_SIGNATURE)) return renderPdf(source, workDirectory);
      BufferedImage image = ImageIO.read(source.toFile());
      if (image == null) throw unsupported();
      Path output = workDirectory.resolve("page-1.png");
      ImageIO.write(toRgb(image), "png", output.toFile());
      return List.of(output);
    } catch (OcrException failure) {
      throw failure;
    } catch (IOException failure) {
      throw new OcrException("OCR_DOCUMENT_INVALID", "Document could not be decoded", failure);
    }
  }

  private List<Path> renderPdf(Path source, Path workDirectory) throws IOException {
    try (PDDocument pdf = Loader.loadPDF(source.toFile())) {
      if (pdf.getNumberOfPages() < 1) {
        throw new OcrException("OCR_DOCUMENT_EMPTY", "PDF contains no pages");
      }
      if (pdf.getNumberOfPages() > properties.maximumPdfPages()) {
        throw new OcrException("OCR_PDF_PAGE_LIMIT", "PDF contains too many pages");
      }
      PDFRenderer renderer = new PDFRenderer(pdf);
      List<Path> pages = new ArrayList<>();
      for (int index = 0; index < pdf.getNumberOfPages(); index++) {
        BufferedImage page = renderer.renderImageWithDPI(index, 300, ImageType.RGB);
        Path output = workDirectory.resolve("page-" + (index + 1) + ".png");
        ImageIO.write(page, "png", output.toFile());
        pages.add(output);
      }
      return List.copyOf(pages);
    } catch (InvalidPasswordException encrypted) {
      throw new OcrException("OCR_PDF_ENCRYPTED", "Encrypted PDFs are not supported", encrypted);
    }
  }

  private static BufferedImage toRgb(BufferedImage source) {
    if (source.getType() == BufferedImage.TYPE_INT_RGB) return source;
    BufferedImage result = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
    var graphics = result.createGraphics();
    try { graphics.drawImage(source, 0, 0, null); } finally { graphics.dispose(); }
    return result;
  }

  private static byte[] readHeader(Path source, int limit) throws IOException {
    try (var input = Files.newInputStream(source)) { return input.readNBytes(limit); }
  }

  private static boolean startsWith(byte[] value, byte[] signature) {
    if (value.length < signature.length) return false;
    for (int index = 0; index < signature.length; index++) if (value[index] != signature[index]) return false;
    return true;
  }

  private static OcrException unsupported() {
    return new OcrException("OCR_MEDIA_TYPE_UNSUPPORTED", "Only PNG, JPEG, and PDF documents are supported");
  }
}
