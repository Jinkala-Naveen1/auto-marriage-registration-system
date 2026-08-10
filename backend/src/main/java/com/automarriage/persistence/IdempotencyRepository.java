package com.automarriage.persistence;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface IdempotencyRepository {
  void lock(UUID actorId, String operation, String key);

  Optional<IdempotencyRecord> find(UUID actorId, String operation, String key);

  IdempotencyRecord reserve(UUID actorId, String operation, String key, String fingerprint,
      UUID applicationId, Instant createdAt);

  IdempotencyRecord complete(UUID actorId, String operation, String key, UUID applicationId,
      long resultingVersion, String responseJson, Instant completedAt);
}
