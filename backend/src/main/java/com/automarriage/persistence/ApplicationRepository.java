package com.automarriage.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface ApplicationRepository {
  ApplicationRecord create(UserRecord owner, Map<String, Object> payload, Instant createdAt);

  Optional<ApplicationRecord> findById(UUID id);

  List<ApplicationRecord> findByOwner(UUID ownerId);

  List<ApplicationRecord> findRegistrarQueue();

  ApplicationRecord updatePayload(
      UUID id, long expectedVersion, Map<String, Object> payload, Instant updatedAt);

  ApplicationRecord transition(
      UUID id,
      long expectedVersion,
      String from,
      String to,
      String comment,
      UserRecord actor,
      Instant occurredAt);
}
