package com.automarriage.storage;

import com.automarriage.evidence.EvidenceStatus;
import com.automarriage.evidence.EvidenceType;

public record DocumentResponse(
    EvidenceType type,
    String originalFilename,
    String detectedMediaType,
    long sizeBytes,
    EvidenceStatus status,
    String processingStatus,
    long version) {}
