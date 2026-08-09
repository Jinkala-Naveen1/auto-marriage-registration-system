package com.automarriage.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ApplicationRecord(
    UUID id,
    String applicationNumber,
    UUID ownerId,
    String status,
    Map<String, Object> payload,
    long version,
    Instant createdAt,
    Instant updatedAt,
    List<Map<String, Object>> history) {}
