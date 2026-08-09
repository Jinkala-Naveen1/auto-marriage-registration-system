package com.automarriage.api;

import com.automarriage.draft.ApplicationDraft;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ApplicationResponse(
    UUID id,
    String applicationNumber,
    UUID ownerId,
    String status,
    ApplicationDraft draft,
    long version,
    Instant createdAt,
    Instant updatedAt,
    List<ApplicationHistoryItem> history) {}
