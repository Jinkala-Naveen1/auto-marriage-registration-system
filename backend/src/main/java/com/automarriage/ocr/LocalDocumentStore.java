package com.automarriage.ocr;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class LocalDocumentStore {
  private static final SecureRandom RANDOM = new SecureRandom();
  private final OcrProperties properties;

  public LocalDocumentStore(OcrProperties properties) {
    this.properties = properties;
  }

  public StoredDocument store(UUID applicationId, String suppliedName, InputStream input, long declaredSize) {
    if (declaredSize > properties.maximumUploadBytes()) {
      throw new OcrException("OCR_UPLOAD_TOO_LARGE", "Document exceeds the upload limit");
    }
    String displayName = safeDisplayName(suppliedName);
    String reference = newReference();
    Path directory = properties.storageRoot().toAbsolutePath().normalize().resolve(applicationId.toString());
    Path destination = contained(directory, reference);
    try {
      Files.createDirectories(directory);
      long written = copyBounded(input, destination);
      if (written == 0) throw new OcrException("OCR_DOCUMENT_EMPTY", "Document is empty");
      return new StoredDocument(reference, displayName, destination, written);
    } catch (OcrException failure) {
      deleteQuietly(destination);
      throw failure;
    } catch (IOException failure) {
      deleteQuietly(destination);
      throw new OcrException("OCR_STORAGE_FAILED", "Document could not be stored", failure);
    }
  }

  public Path resolveForProcessing(UUID applicationId, String reference) {
    if (reference == null || !reference.matches("[A-Za-z0-9_-]{20,128}")) {
      throw new OcrException("OCR_STORAGE_UNSAFE", "Document reference is invalid");
    }
    Path directory = properties.storageRoot().toAbsolutePath().normalize().resolve(applicationId.toString());
    return contained(directory, reference);
  }

  private long copyBounded(InputStream input, Path destination) throws IOException {
    long total = 0;
    byte[] buffer = new byte[8192];
    try (var output = Files.newOutputStream(destination, StandardOpenOption.CREATE_NEW)) {
      int count;
      while ((count = input.read(buffer)) >= 0) {
        total += count;
        if (total > properties.maximumUploadBytes()) {
          throw new OcrException("OCR_UPLOAD_TOO_LARGE", "Document exceeds the upload limit");
        }
        output.write(buffer, 0, count);
      }
    }
    return total;
  }

  private static Path contained(Path directory, String filename) {
    Path destination = directory.resolve(filename).normalize();
    if (!destination.startsWith(directory)) {
      throw new OcrException("OCR_STORAGE_UNSAFE", "Document storage target is invalid");
    }
    return destination;
  }

  private static String safeDisplayName(String suppliedName) {
    String candidate;
    try {
      candidate = Path.of(suppliedName == null ? "document" : suppliedName.replace('\\', '/'))
          .getFileName().toString();
    } catch (RuntimeException invalid) {
      candidate = "document";
    }
    String safe = candidate.replaceAll("[^A-Za-z0-9._() -]", "_").strip();
    if (safe.isEmpty()) return "document";
    return safe.substring(0, Math.min(safe.length(), 120));
  }

  private static String newReference() {
    byte[] random = new byte[24];
    RANDOM.nextBytes(random);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(random);
  }

  private static void deleteQuietly(Path path) {
    try { Files.deleteIfExists(path); } catch (IOException ignored) { }
  }
}
