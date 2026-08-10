package com.automarriage.auth;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JdbcSessionRepository implements SessionRepository {
  private static final String SELECT = "select id, user_id, client_type, credential_hash, csrf_hash, "
      + "created_at, last_used_at, idle_expires_at, absolute_expires_at, revoked_at from auth_sessions ";

  private final JdbcTemplate jdbc;

  public JdbcSessionRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional
  public AuthSession create(AuthSession session) {
    jdbc.update("insert into auth_sessions (id, user_id, client_type, credential_hash, csrf_hash, "
            + "created_at, last_used_at, idle_expires_at, absolute_expires_at, revoked_at) "
            + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        session.id(), session.userId(), session.clientType().name(), session.credentialHash(),
        session.csrfHash(), timestamp(session.createdAt()), timestamp(session.lastUsedAt()),
        timestamp(session.idleExpiresAt()), timestamp(session.absoluteExpiresAt()),
        timestamp(session.revokedAt()));
    return require(session.id());
  }

  @Override
  public Optional<AuthSession> findByCredentialHash(String credentialHash) {
    return jdbc.query(SELECT + "where credential_hash = ?", this::map, credentialHash).stream()
        .findFirst();
  }

  @Override
  @Transactional
  public AuthSession touch(UUID id, Instant lastUsedAt, Instant idleExpiresAt) {
    int updated = jdbc.update("update auth_sessions set last_used_at = ?, idle_expires_at = ? "
            + "where id = ? and revoked_at is null and last_used_at <= ? and idle_expires_at > ? "
            + "and absolute_expires_at > ? and ? <= absolute_expires_at",
        timestamp(lastUsedAt), timestamp(idleExpiresAt), id, timestamp(lastUsedAt),
        timestamp(lastUsedAt), timestamp(lastUsedAt), timestamp(idleExpiresAt));
    requireUpdated(updated);
    return require(id);
  }

  @Override
  public boolean revoke(UUID id, Instant revokedAt) {
    return jdbc.update("update auth_sessions set revoked_at = ? where id = ? and revoked_at is null",
        timestamp(revokedAt), id) == 1;
  }

  private AuthSession require(UUID id) {
    return jdbc.query(SELECT + "where id = ?", this::map, id).stream().findFirst()
        .orElseThrow(() -> new IllegalStateException("Authentication session disappeared: " + id));
  }

  private AuthSession map(ResultSet rs, int rowNumber) throws SQLException {
    var revokedAt = rs.getObject("revoked_at", java.time.OffsetDateTime.class);
    return new AuthSession(
        rs.getObject("id", UUID.class),
        rs.getObject("user_id", UUID.class),
        ClientType.valueOf(rs.getString("client_type")),
        rs.getString("credential_hash"),
        rs.getString("csrf_hash"),
        instant(rs, "created_at"),
        instant(rs, "last_used_at"),
        instant(rs, "idle_expires_at"),
        instant(rs, "absolute_expires_at"),
        revokedAt == null ? null : revokedAt.toInstant());
  }

  private static Instant instant(ResultSet rs, String column) throws SQLException {
    return rs.getObject(column, java.time.OffsetDateTime.class).toInstant();
  }

  private static Timestamp timestamp(Instant instant) {
    return instant == null ? null : Timestamp.from(instant);
  }

  private static void requireUpdated(int updated) {
    if (updated != 1) throw new IllegalStateException("Authentication session cannot be touched");
  }
}
