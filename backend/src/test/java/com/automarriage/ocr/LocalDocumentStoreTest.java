package com.automarriage.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalDocumentStoreTest {
  private static final UUID APPLICATION_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
  private static final byte[] CONTENT = "synthetic-document".getBytes();

  @TempDir Path temporaryDirectory;
  private LocalDocumentStore store;

  @BeforeEach
  void setUp() {
    store = new LocalDocumentStore(new OcrProperties(
        temporaryDirectory, 1024, 4, Duration.ofSeconds(5), "tesseract"));
  }

  @Test
  void storesBelowConfiguredRootWithOpaqueReferenceAndSafeDisplayName() throws Exception {
    StoredDocument stored = store.store(APPLICATION_ID, "../bride card.png",
        new ByteArrayInputStream(CONTENT), CONTENT.length);

    assertThat(stored.originalFilename()).isEqualTo("bride card.png");
    assertThat(stored.reference()).matches("[A-Za-z0-9_-]{32}");
    assertThat(stored.path()).startsWith(temporaryDirectory.resolve(APPLICATION_ID.toString()));
    assertThat(Files.readAllBytes(stored.path())).isEqualTo(CONTENT);
    assertThat(store.resolveForProcessing(APPLICATION_ID, stored.reference())).isEqualTo(stored.path());
  }

  @Test
  void rejectsDeclaredOrStreamedContentOverTheLimitWithoutLeavingAFile() throws Exception {
    assertOcrCode(() -> store.store(APPLICATION_ID, "large.png",
        new ByteArrayInputStream(CONTENT), 1025), "OCR_UPLOAD_TOO_LARGE");
    assertOcrCode(() -> store.store(APPLICATION_ID, "unknown.png",
        new ByteArrayInputStream(new byte[1025]), -1), "OCR_UPLOAD_TOO_LARGE");

    Path applicationDirectory = temporaryDirectory.resolve(APPLICATION_ID.toString());
    assertThat(Files.exists(applicationDirectory) ? Files.list(applicationDirectory).toList() : java.util.List.of())
        .isEmpty();
  }

  @Test
  void rejectsUnsafeReferenceResolution() {
    assertOcrCode(() -> store.resolveForProcessing(APPLICATION_ID, "../outside"), "OCR_STORAGE_UNSAFE");
  }

  private static void assertOcrCode(ThrowingAction action, String code) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(OcrException.class,
            error -> assertThat(error.code()).isEqualTo(code));
  }

  @FunctionalInterface
  private interface ThrowingAction { void run() throws Exception; }
}
