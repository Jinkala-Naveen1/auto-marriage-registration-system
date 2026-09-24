package com.automarriage.snapshot;

import com.automarriage.evidence.EvidenceStatus;
import com.automarriage.evidence.EvidenceType;

public record SubmissionSnapshotDocument(
    EvidenceType type,
    String originalFilename,
    String detectedMediaType,
    Long sizeBytes,
    String sha256,
    String storageReference,
    EvidenceStatus status,
    String registrarNote,
    long documentVersion) {}
