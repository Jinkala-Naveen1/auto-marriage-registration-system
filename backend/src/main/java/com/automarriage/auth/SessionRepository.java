package com.automarriage.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface SessionRepository {
  AuthSession create(AuthSession session);

  Optional<AuthSession> findByCredentialHash(String credentialHash);

  Optional<AuthSession> touch(UUID id, Instant lastUsedAt, Instant idleExpiresAt);

  boolean revoke(UUID id, Instant revokedAt);
}
