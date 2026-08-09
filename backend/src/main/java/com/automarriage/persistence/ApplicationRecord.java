package com.automarriage.persistence;

import com.automarriage.draft.ApplicationPayload;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ApplicationRecord(
    UUID id,
    String applicationNumber,
    UUID ownerId,
    String status,
    ApplicationPayload payload,
    long version,
    Instant createdAt,
    Instant updatedAt,
    List<Map<String, Object>> history) {}
