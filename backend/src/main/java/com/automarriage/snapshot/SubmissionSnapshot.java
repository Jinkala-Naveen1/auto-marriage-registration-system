package com.automarriage.snapshot;

import com.automarriage.draft.ApplicationDraft;
import com.automarriage.evidence.DeclarationType;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record SubmissionSnapshot(
    UUID id,
    UUID applicationId,
    int submissionNumber,
    long applicationVersion,
    int schemaVersion,
    ApplicationDraft draft,
    Set<DeclarationType> acceptedDeclarations,
    Instant submittedAt,
    UUID submittedBy,
    List<SubmissionSnapshotDocument> documents) {
  public SubmissionSnapshot {
    acceptedDeclarations = acceptedDeclarations == null ? Set.of() : Set.copyOf(acceptedDeclarations);
    documents = documents == null ? List.of() : List.copyOf(documents);
  }
}
