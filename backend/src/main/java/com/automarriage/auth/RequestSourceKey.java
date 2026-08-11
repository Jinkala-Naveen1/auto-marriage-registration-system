package com.automarriage.auth;

public final class RequestSourceKey {
  private final String value;

  private RequestSourceKey(String value) {
    if (value == null || !value.matches("[0-9a-f]{64}")) {
      throw new IllegalArgumentException("Request source key must be a SHA-256 hash");
    }
    this.value = value;
  }

  public String value() { return value; }

  public static RequestSourceKey fromTrustedInput(
      String rawSource, CredentialHasher hasher, AuthProperties properties) {
    if (rawSource == null || rawSource.isBlank()) {
      throw new IllegalArgumentException("Request source is required");
    }
    return new RequestSourceKey(hasher.hash(
        "request-source:" + properties.requestSourcePepper() + ":" + rawSource));
  }

  @Override public boolean equals(Object other) {
    return other instanceof RequestSourceKey key && value.equals(key.value);
  }

  @Override public int hashCode() { return value.hashCode(); }
}
