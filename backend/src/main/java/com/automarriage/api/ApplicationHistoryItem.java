package com.automarriage.api;

import java.time.Instant;

public record ApplicationHistoryItem(
    String from, String to, String comment, String actorRole, Instant at) {}
