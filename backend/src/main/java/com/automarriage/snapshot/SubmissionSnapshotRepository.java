package com.automarriage.snapshot;

import com.automarriage.evidence.ApplicationDeclaration;
import com.automarriage.evidence.ApplicationEvidence;
import com.automarriage.persistence.ApplicationRecord;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubmissionSnapshotRepository {
  SubmissionSnapshot create(
      ApplicationRecord application,
      List<ApplicationEvidence> evidence,
      List<ApplicationDeclaration> declarations,
      UUID submittedBy,
      Instant submittedAt);

  Optional<SubmissionSnapshot> findLatest(UUID applicationId);

  Optional<SubmissionSnapshot> findByNumber(UUID applicationId, int submissionNumber);

  List<SubmissionVersionSummary> listVersions(UUID applicationId);
}
