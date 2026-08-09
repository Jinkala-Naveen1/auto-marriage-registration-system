package com.automarriage.draft;

import jakarta.validation.Valid;
import java.util.List;

public record ApplicationDraft(
    int schemaVersion,
    @Valid ApplicationMetadataDraft application,
    @Valid PartyDraft bride,
    @Valid PartyDraft groom,
    @Valid MarriageDetailsDraft marriage,
    @Valid List<@Valid WitnessDraft> witnesses,
    @Valid DraftProgress progress) {
  public static final int CURRENT_SCHEMA_VERSION = 1;

  public ApplicationDraft {
    witnesses = witnesses == null ? List.of() : List.copyOf(witnesses);
    progress = progress == null ? DraftProgress.empty() : progress;
  }

  public static ApplicationDraft empty() {
    return new ApplicationDraft(CURRENT_SCHEMA_VERSION, null, null, null, null, List.of(), DraftProgress.empty());
  }
}
