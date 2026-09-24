package com.automarriage.evidence;

import java.time.Instant;

public record EvidenceResponse(
    EvidenceType type,
    String originalFilename,
    String reference,
    EvidenceStatus status,
    String registrarNote,
    long version,
    Instant createdAt,
    Instant updatedAt,
    String processingStatus) {}
