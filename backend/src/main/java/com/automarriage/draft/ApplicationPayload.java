package com.automarriage.draft;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;

public record ApplicationPayload(ApplicationDraft draft, Map<String, JsonNode> retainedLegacy) {
  public ApplicationPayload {
    draft = draft == null ? ApplicationDraft.empty() : draft;
    retainedLegacy = retainedLegacy == null ? Map.of() : Map.copyOf(retainedLegacy);
  }
}
