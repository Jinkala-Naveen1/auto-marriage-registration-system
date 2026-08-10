package com.automarriage.auth;

import java.time.Instant;
import java.util.UUID;

public record AuthSession(
    UUID id,
    UUID userId,
    ClientType clientType,
    String credentialHash,
    String csrfHash,
    Instant createdAt,
    Instant lastUsedAt,
    Instant idleExpiresAt,
    Instant absoluteExpiresAt,
    Instant revokedAt) {}
