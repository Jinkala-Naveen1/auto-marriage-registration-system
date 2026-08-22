package com.automarriage.evidence;

public record ReviewEvidenceRequest(EvidenceStatus status, String note, long expectedVersion) {}
