package com.automarriage.snapshot;

import java.time.Instant;

public record SubmissionVersionSummary(int submissionNumber, Instant submittedAt) {}
