package com.automarriage.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.stereotype.Component;

@Component
public class CredentialHasher {
  private final SecureRandom secureRandom;

  public CredentialHasher() {
    this(new SecureRandom());
  }

  public CredentialHasher(SecureRandom secureRandom) {
    this.secureRandom = secureRandom;
  }

  public String hash(String rawValue) {
    return HexFormat.of().formatHex(sha256(rawValue));
  }

  public boolean matches(String rawValue, String hash) {
    return MessageDigest.isEqual(
        hash(rawValue).getBytes(StandardCharsets.UTF_8), hash.getBytes(StandardCharsets.UTF_8));
  }

  public String newToken() {
    var token = new byte[32];
    secureRandom.nextBytes(token);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(token);
  }

  private byte[] sha256(String value) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is not available", exception);
    }
  }
}
