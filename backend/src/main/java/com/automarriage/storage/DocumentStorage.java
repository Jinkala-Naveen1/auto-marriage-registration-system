package com.automarriage.storage;

import com.automarriage.evidence.EvidenceType;
import java.io.InputStream;
import java.util.UUID;

public interface DocumentStorage {
  StoredDocument put(UUID applicationId, EvidenceType type, InputStream content, long size);
  InputStream open(String storageReference);
  void delete(String storageReference);
}
