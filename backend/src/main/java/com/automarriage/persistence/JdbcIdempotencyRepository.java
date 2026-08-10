package com.automarriage.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcIdempotencyRepository implements IdempotencyRepository {
  private static final String SELECT = "select actor_id, operation, idempotency_key, "
      + "request_fingerprint, application_id, resulting_version, state, response_json::text, "
      + "created_at, completed_at from operation_idempotency "
      + "where actor_id = ? and operation = ? and idempotency_key = ?";

  private final JdbcTemplate jdbc;

  public JdbcIdempotencyRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void lock(UUID actorId, String operation, String key) {
    jdbc.queryForList(
        "select pg_advisory_xact_lock(hashtextextended(?, 0))",
        actorId + "\n" + operation + "\n" + key);
  }

  @Override
  public Optional<IdempotencyRecord> find(UUID actorId, String operation, String key) {
    return jdbc.query(SELECT, this::map, actorId, operation, key).stream().findFirst();
  }

  @Override
  public IdempotencyRecord reserve(UUID actorId, String operation, String key, String fingerprint,
      UUID applicationId, Instant createdAt) {
    jdbc.update("insert into operation_idempotency (actor_id, operation, idempotency_key, "
            + "request_fingerprint, application_id, state, created_at) values (?, ?, ?, ?, ?, 'PENDING', ?)",
        actorId, operation, key, fingerprint, applicationId, Timestamp.from(createdAt));
    return require(actorId, operation, key);
  }

  @Override
  public IdempotencyRecord complete(UUID actorId, String operation, String key, UUID applicationId,
      long resultingVersion, String responseJson, Instant completedAt) {
    int updated = jdbc.update("update operation_idempotency set resulting_version = ?, "
            + "state = 'COMPLETED', response_json = cast(? as jsonb), completed_at = ? "
            + "where actor_id = ? and operation = ? and idempotency_key = ? "
            + "and application_id = ? and state = 'PENDING'",
        resultingVersion, responseJson, Timestamp.from(completedAt), actorId, operation, key, applicationId);
    if (updated != 1) {
      throw new IllegalStateException("Idempotency reservation cannot be completed");
    }
    return require(actorId, operation, key);
  }

  private IdempotencyRecord require(UUID actorId, String operation, String key) {
    return find(actorId, operation, key)
        .orElseThrow(() -> new IllegalStateException("Idempotency record disappeared"));
  }

  private IdempotencyRecord map(ResultSet rs, int rowNumber) throws SQLException {
    var completed = rs.getObject("completed_at", java.time.OffsetDateTime.class);
    return new IdempotencyRecord(rs.getObject("actor_id", UUID.class), rs.getString("operation"),
        rs.getString("idempotency_key"), rs.getString("request_fingerprint"),
        rs.getObject("application_id", UUID.class), (Long) rs.getObject("resulting_version"),
        rs.getString("state"), rs.getString("response_json"),
        rs.getObject("created_at", java.time.OffsetDateTime.class).toInstant(),
        completed == null ? null : completed.toInstant());
  }
}
