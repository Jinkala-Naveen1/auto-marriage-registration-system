package com.automarriage.storage;

import com.automarriage.evidence.EvidenceType;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import java.io.InputStream;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

public final class MinioDocumentStorage implements DocumentStorage {
  private final MinioClient client;
  private final String bucket;

  public MinioDocumentStorage(MinioClient client, String bucket) {
    this.client = client;
    this.bucket = bucket;
  }

  @Override
  public StoredDocument put(UUID applicationId, EvidenceType type, InputStream content, long size) {
    String reference = applicationId + "/" + type.name() + "/" + UUID.randomUUID();
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      client.putObject(PutObjectArgs.builder().bucket(bucket).object(reference)
          .stream(new DigestInputStream(content, digest), size, -1L).build());
      return new StoredDocument(reference, HexFormat.of().formatHex(digest.digest()), size);
    } catch (Exception exception) {
      throw new DocumentStorageException("Unable to store document", exception);
    }
  }

  @Override
  public InputStream open(String storageReference) {
    try {
      return client.getObject(GetObjectArgs.builder().bucket(bucket).object(storageReference).build());
    } catch (Exception exception) {
      throw new DocumentStorageException("Unable to open document", exception);
    }
  }

  @Override
  public void delete(String storageReference) {
    try {
      client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(storageReference).build());
    } catch (Exception exception) {
      throw new DocumentStorageException("Unable to delete document", exception);
    }
  }
}
