package com.automarriage.snapshot;

import com.automarriage.evidence.EvidenceStatus;
import com.automarriage.evidence.EvidenceType;

public record SubmissionDocumentSummary(
    EvidenceType type,
    String originalFilename,
    String detectedMediaType,
    Long sizeBytes,
    EvidenceStatus status,
    String registrarNote) {}
