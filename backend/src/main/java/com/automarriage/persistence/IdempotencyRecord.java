package com.automarriage.persistence;

import java.time.Instant;
import java.util.UUID;

public record IdempotencyRecord(
    UUID actorId, String operation, String key, String fingerprint, UUID applicationId,
    Long resultingVersion, String state, String responseJson, Instant createdAt, Instant completedAt) {}
