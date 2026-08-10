package com.automarriage.auth;

public record RequestSourceKey(String value) {
  public RequestSourceKey {
    if (value == null || !value.matches("[0-9a-f]{64}")) {
      throw new IllegalArgumentException("Request source key must be a SHA-256 hash");
    }
  }

  public static RequestSourceKey fromTrustedInput(
      String rawSource, CredentialHasher hasher, AuthProperties properties) {
    if (rawSource == null || rawSource.isBlank()) {
      throw new IllegalArgumentException("Request source is required");
    }
    return new RequestSourceKey(hasher.hash(
        "request-source:" + properties.requestSourcePepper() + ":" + rawSource));
  }
}
