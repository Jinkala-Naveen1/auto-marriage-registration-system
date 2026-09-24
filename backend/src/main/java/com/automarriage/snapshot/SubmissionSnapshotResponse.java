package com.automarriage.snapshot;

import com.automarriage.draft.ApplicationDraft;
import com.automarriage.evidence.DeclarationType;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record SubmissionSnapshotResponse(
    UUID applicationId,
    String applicationNumber,
    String status,
    int submissionNumber,
    Instant submittedAt,
    ApplicationDraft draft,
    Set<DeclarationType> acceptedDeclarations,
    List<SubmissionDocumentSummary> documents,
    List<SubmissionVersionSummary> availableVersions) {}
