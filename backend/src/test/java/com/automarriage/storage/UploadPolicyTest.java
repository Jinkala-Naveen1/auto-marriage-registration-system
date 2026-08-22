package com.automarriage.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class UploadPolicyTest {
  private final UploadPolicy policy = new UploadPolicy(10 * 1024 * 1024);

  @Test
  void acceptsPdfPngAndJpegUsingDetectedMagicBytes() {
    assertThat(policy.validate("identity.pdf", "application/pdf", bytes("%PDF-1.7\n")) .detectedMediaType())
        .isEqualTo("application/pdf");
    assertThat(policy.validate("photo.png", "image/png", new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a}) .detectedMediaType())
        .isEqualTo("image/png");
    assertThat(policy.validate("photo.jpg", "image/jpeg", new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xe0}) .detectedMediaType())
        .isEqualTo("image/jpeg");
  }

  @Test
  void rejectsMediaMismatchOversizeUnsafeNamesAndEicar() {
    assertCode("DOCUMENT_MEDIA_TYPE_MISMATCH", () -> policy.validate("id.pdf", "image/png", bytes("%PDF-1.7")));
    assertCode("DOCUMENT_TOO_LARGE", () -> policy.validate("id.pdf", "application/pdf", new byte[10 * 1024 * 1024 + 1]));
    assertCode("DOCUMENT_FILENAME_INVALID", () -> policy.validate("../id.pdf", "application/pdf", bytes("%PDF-1.7")));
    assertCode("DOCUMENT_MALWARE_DETECTED", () -> policy.validate("id.pdf", "application/pdf",
        bytes("%PDF-1.7 X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*")));
  }

  @Test
  void trimsAValidDisplayFilename() {
    assertThat(policy.validate("  identity proof.pdf  ", "application/pdf", bytes("%PDF-1.7")) .filename())
        .isEqualTo("identity proof.pdf");
  }

  private static byte[] bytes(String value) {
    return value.getBytes(StandardCharsets.US_ASCII);
  }

  private static void assertCode(String code, Runnable action) {
    assertThatThrownBy(action::run).isInstanceOf(DocumentPolicyException.class).hasMessageContaining(code);
  }
}
