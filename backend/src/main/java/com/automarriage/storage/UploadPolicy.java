package com.automarriage.storage;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

public final class UploadPolicy {
  private static final Map<String, String> EXTENSIONS = Map.of(
      "application/pdf", ".pdf", "image/png", ".png", "image/jpeg", ".jpg");
  private static final byte[] EICAR = "EICAR-STANDARD-ANTIVIRUS-TEST-FILE".getBytes(StandardCharsets.US_ASCII);
  private final long maximumBytes;

  public UploadPolicy(long maximumBytes) {
    if (maximumBytes <= 0) throw new IllegalArgumentException("maximumBytes must be positive");
    this.maximumBytes = maximumBytes;
  }

  public ValidatedUpload validate(String originalFilename, String declaredMediaType, byte[] content) {
    if (content == null || content.length == 0) throw new DocumentPolicyException("DOCUMENT_EMPTY");
    if (content.length > maximumBytes) throw new DocumentPolicyException("DOCUMENT_TOO_LARGE");
    String filename = safeFilename(originalFilename);
    if (contains(content, EICAR)) throw new DocumentPolicyException("DOCUMENT_MALWARE_DETECTED");
    String detected = detect(content);
    if (detected == null) throw new DocumentPolicyException("DOCUMENT_MEDIA_TYPE_UNSUPPORTED");
    String declared = declaredMediaType == null ? "" : declaredMediaType.toLowerCase(Locale.ROOT);
    String lowerName = filename.toLowerCase(Locale.ROOT);
    boolean jpegExtension = detected.equals("image/jpeg") && (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg"));
    if (!detected.equals(declared) || (!jpegExtension && !lowerName.endsWith(EXTENSIONS.get(detected)))) {
      throw new DocumentPolicyException("DOCUMENT_MEDIA_TYPE_MISMATCH");
    }
    return new ValidatedUpload(filename, detected, content.length);
  }

  private static String safeFilename(String value) {
    if (value == null) throw new DocumentPolicyException("DOCUMENT_FILENAME_INVALID");
    String filename = value.trim();
    if (filename.isEmpty() || filename.length() > 120 || filename.contains("/") || filename.contains("\\")
        || filename.contains("..") || !filename.matches("[A-Za-z0-9][A-Za-z0-9._() -]*")) {
      throw new DocumentPolicyException("DOCUMENT_FILENAME_INVALID");
    }
    return filename;
  }

  private static String detect(byte[] bytes) {
    if (startsWith(bytes, "%PDF-".getBytes(StandardCharsets.US_ASCII))) return "application/pdf";
    if (startsWith(bytes, new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a})) return "image/png";
    if (bytes.length >= 3 && bytes[0] == (byte) 0xff && bytes[1] == (byte) 0xd8 && bytes[2] == (byte) 0xff) return "image/jpeg";
    return null;
  }

  private static boolean startsWith(byte[] value, byte[] prefix) {
    if (value.length < prefix.length) return false;
    for (int i = 0; i < prefix.length; i++) if (value[i] != prefix[i]) return false;
    return true;
  }

  private static boolean contains(byte[] value, byte[] pattern) {
    for (int i = 0; i <= value.length - pattern.length; i++) {
      int j = 0;
      while (j < pattern.length && value[i + j] == pattern[j]) j++;
      if (j == pattern.length) return true;
    }
    return false;
  }

  public record ValidatedUpload(String filename, String detectedMediaType, long sizeBytes) {}
}
