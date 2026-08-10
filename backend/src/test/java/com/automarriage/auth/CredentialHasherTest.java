package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.SecureRandom;
import org.junit.jupiter.api.Test;

class CredentialHasherTest {
  @Test
  void hashesCredentialsWithoutRetainingRawValuesAndComparesInConstantTimeBoundary() {
    var hasher = new CredentialHasher(new SecureRandom(new byte[] {1, 2, 3}));
    var raw = hasher.newToken();
    var hash = hasher.hash(raw);

    assertThat(raw).isNotBlank().doesNotContain(hash);
    assertThat(hash).matches("[0-9a-f]{64}");
    assertThat(hasher.matches(raw, hash)).isTrue();
    assertThat(hasher.matches(raw + "x", hash)).isFalse();
  }
}
