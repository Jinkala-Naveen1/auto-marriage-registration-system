package com.automarriage.api;

import java.time.Instant;
import java.util.UUID;

public record ApplicationSummary(
    UUID id,
    String applicationNumber,
    String status,
    String brideName,
    String groomName,
    Instant updatedAt,
    String nextAction,
    long version) {}
