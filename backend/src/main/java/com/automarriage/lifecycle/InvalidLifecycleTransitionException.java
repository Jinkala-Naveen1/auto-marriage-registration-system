package com.automarriage.lifecycle;

public final class InvalidLifecycleTransitionException extends RuntimeException {
  public InvalidLifecycleTransitionException(String from, String to, String actorRole) {
    super("Transition " + from + " -> " + to + " is not allowed for " + actorRole);
  }
}
