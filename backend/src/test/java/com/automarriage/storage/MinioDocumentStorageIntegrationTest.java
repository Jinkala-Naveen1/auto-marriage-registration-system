package com.automarriage.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.automarriage.evidence.EvidenceType;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@Testcontainers
class MinioDocumentStorageIntegrationTest {
  private static final String ACCESS_KEY = "localtestaccess";
  private static final String SECRET_KEY = "localtestsecret123";
  private static final String BUCKET = "documents-test";

  @Container
  static final GenericContainer<?> minio = new GenericContainer<>(
      DockerImageName.parse("minio/minio:RELEASE.2025-04-22T22-12-26Z"))
      .withEnv("MINIO_ROOT_USER", ACCESS_KEY)
      .withEnv("MINIO_ROOT_PASSWORD", SECRET_KEY)
      .withCommand("server", "/data")
      .withExposedPorts(9000);

  static MinioDocumentStorage storage;

  @BeforeAll
  static void createStorage() throws Exception {
    var client = MinioClient.builder().endpoint(
        "http://" + minio.getHost() + ":" + minio.getMappedPort(9000))
        .credentials(ACCESS_KEY, SECRET_KEY).build();
    client.makeBucket(MakeBucketArgs.builder().bucket(BUCKET).build());
    storage = new MinioDocumentStorage(client, BUCKET);
  }

  @Test
  void storesStreamsAndDeletesPrivateBytes() throws Exception {
    byte[] bytes = "%PDF-1.7 private".getBytes(StandardCharsets.US_ASCII);
    StoredDocument stored = storage.put(UUID.randomUUID(), EvidenceType.BRIDE_IDENTITY,
        new ByteArrayInputStream(bytes), bytes.length);

    try (var content = storage.open(stored.storageReference())) {
      assertThat(content.readAllBytes()).isEqualTo(bytes);
    }
    assertThat(stored.storageReference()).doesNotContain("private").contains("BRIDE_IDENTITY");
    assertThat(stored.sha256()).hasSize(64);

    storage.delete(stored.storageReference());
    org.assertj.core.api.Assertions.assertThatThrownBy(() -> storage.open(stored.storageReference()))
        .isInstanceOf(DocumentStorageException.class);
  }
}
