package com.automarriage.lifecycle;

import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public final class ApplicationLifecycle {
  private static final Set<Transition> ALLOWED = Set.of(
      new Transition("DRAFT", "SUBMITTED", "CITIZEN"),
      new Transition("CORRECTION_REQUESTED", "SUBMITTED", "CITIZEN"),
      new Transition("SUBMITTED", "CORRECTION_REQUESTED", "REGISTRAR"),
      new Transition("SUBMITTED", "REJECTED", "REGISTRAR"),
      new Transition("SUBMITTED", "APPROVED", "REGISTRAR"));

  public void requireAllowed(String from, String to, String actorRole) {
    if (!ALLOWED.contains(new Transition(from, to, actorRole))) {
      throw new InvalidLifecycleTransitionException(from, to, actorRole);
    }
  }

  private record Transition(String from, String to, String actorRole) {}
}
