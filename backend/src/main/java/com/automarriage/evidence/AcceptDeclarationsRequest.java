package com.automarriage.evidence;

import java.util.Set;

public record AcceptDeclarationsRequest(Set<DeclarationType> acceptedDeclarations) {
  public AcceptDeclarationsRequest {
    acceptedDeclarations = acceptedDeclarations == null ? null : Set.copyOf(acceptedDeclarations);
  }
}
