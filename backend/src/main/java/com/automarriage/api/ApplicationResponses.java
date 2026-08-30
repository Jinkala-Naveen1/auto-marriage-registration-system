package com.automarriage.api;

import com.automarriage.persistence.ApplicationRecord;
import java.time.Instant;
import java.util.Map;

public final class ApplicationResponses {
  private ApplicationResponses() {}

  public static ApplicationResponse from(ApplicationRecord record) {
    return new ApplicationResponse(record.id(), record.applicationNumber(), record.ownerId(), record.status(),
        record.payload().draft(), record.version(), record.createdAt(), record.updatedAt(),
        record.history().stream().map(ApplicationResponses::history).toList());
  }

  private static ApplicationHistoryItem history(Map<String, Object> item) {
    Object at = item.get("at");
    return new ApplicationHistoryItem(text(item.get("from")), text(item.get("to")),
        text(item.get("comment")), text(item.get("actorRole")), at == null ? null : Instant.parse(at.toString()));
  }

  private static String text(Object value) { return value == null ? null : value.toString(); }
}
