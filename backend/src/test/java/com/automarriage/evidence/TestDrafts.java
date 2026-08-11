package com.automarriage.evidence;

import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.ApplicationPayload;
import com.automarriage.draft.PartyDraft;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;

final class TestDrafts {
  private TestDrafts() {}

  static ApplicationPayload payload(String brideName) {
    return new ApplicationPayload(
        new ApplicationDraft(1, null, new PartyDraft(brideName, null, null, null, null),
            null, null, null, null), Map.<String, JsonNode>of());
  }
}
