package com.automarriage.status;

import java.time.Instant;

public record CitizenTimelineItem(String eventType, Instant occurredAt, String actorCategory) {}
