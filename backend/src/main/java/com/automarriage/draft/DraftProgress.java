package com.automarriage.draft;

import java.util.Set;

public record DraftProgress(DraftStep currentStep, Set<DraftSection> completedSections) {
  public DraftProgress {
    currentStep = currentStep == null ? DraftStep.APPLICATION : currentStep;
    completedSections = completedSections == null ? Set.of() : Set.copyOf(completedSections);
  }

  public static DraftProgress empty() {
    return new DraftProgress(DraftStep.APPLICATION, Set.of());
  }
}
