package com.automarriage.evidence;

import java.time.Instant;
import java.util.UUID;

public record DeclarationResponse(
    DeclarationType type,
    UUID acceptedBy,
    Instant acceptedAt,
    long version) {}
