package com.automarriage.persistence;

import com.automarriage.draft.ApplicationPayload;
import com.automarriage.draft.ApplicationPayloadCodec;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JdbcApplicationRepository implements ApplicationRepository {
  private static final String SELECT_APPLICATION =
      "select id, application_number, owner_id, status, payload, version, created_at, updated_at "
          + "from marriage_applications ";
  private static final String SELECT_HISTORY =
      "select from_status, to_status, comment, actor_role, occurred_at "
          + "from application_history where application_id = ? order by id";

  private final JdbcTemplate jdbc;
  private final ApplicationPayloadCodec payloadCodec;

  public JdbcApplicationRepository(JdbcTemplate jdbc, ApplicationPayloadCodec payloadCodec) {
    this.jdbc = jdbc;
    this.payloadCodec = payloadCodec;
  }

  @Override
  @Transactional
  public ApplicationRecord create(UserRecord owner, ApplicationPayload payload, Instant createdAt) {
    var id = UUID.randomUUID();
    jdbc.update(
        "insert into marriage_applications "
            + "(id, application_number, owner_id, status, payload, version, created_at, updated_at) "
            + "values (?, 'MAR-' || nextval('application_number_seq'), ?, 'DRAFT', cast(? as jsonb), 0, ?, ?)",
        id, owner.id(), json(payload), timestamp(createdAt), timestamp(createdAt));
    insertHistory(id, null, "DRAFT", "Draft created", owner, createdAt);
    return require(id);
  }

  @Override
  public Optional<ApplicationRecord> findById(UUID id) {
    return jdbc.query(SELECT_APPLICATION + "where id = ?", this::application, id).stream()
        .findFirst();
  }

  @Override
  public List<ApplicationRecord> findByOwner(UUID ownerId) {
    return jdbc.query(
        SELECT_APPLICATION + "where owner_id = ? order by created_at, application_number",
        this::application, ownerId);
  }

  @Override
  public List<ApplicationRecord> findRegistrarQueue() {
    return jdbc.query(
        SELECT_APPLICATION + "where status <> 'DRAFT' order by created_at, application_number",
        this::application);
  }

  @Override
  @Transactional
  public ApplicationRecord updatePayload(
      UUID id, long expectedVersion, ApplicationPayload payload, Instant updatedAt) {
    var updated = jdbc.update(
        "update marriage_applications set payload = cast(? as jsonb), updated_at = ?, "
            + "version = version + 1 where id = ? and version = ? "
            + "and status in ('DRAFT', 'CORRECTION_REQUESTED')",
        json(payload), timestamp(updatedAt), id, expectedVersion);
    requireUpdated(updated);
    return require(id);
  }

  @Override
  @Transactional
  public ApplicationRecord transition(
      UUID id,
      long expectedVersion,
      String from,
      String to,
      String comment,
      UserRecord actor,
      Instant occurredAt) {
    var updated = jdbc.update(
        "update marriage_applications set status = ?, updated_at = ?, version = version + 1 "
            + "where id = ? and version = ? and status = ?",
        to, timestamp(occurredAt), id, expectedVersion, from);
    requireUpdated(updated);
    insertHistory(id, from, to, comment, actor, occurredAt);
    return require(id);
  }

  private ApplicationRecord application(ResultSet rs, int rowNumber) throws SQLException {
    var id = rs.getObject("id", UUID.class);
    return new ApplicationRecord(
        id,
        rs.getString("application_number"),
        rs.getObject("owner_id", UUID.class),
        rs.getString("status"),
        payload(rs.getString("payload")),
        rs.getLong("version"),
        rs.getObject("created_at", java.time.OffsetDateTime.class).toInstant(),
        rs.getObject("updated_at", java.time.OffsetDateTime.class).toInstant(),
        history(id));
  }

  private List<Map<String, Object>> history(UUID applicationId) {
    return jdbc.query(SELECT_HISTORY, (rs, rowNumber) -> {
      var item = new LinkedHashMap<String, Object>();
      item.put("from", rs.getString("from_status"));
      item.put("to", rs.getString("to_status"));
      item.put("comment", rs.getString("comment"));
      item.put("actorRole", rs.getString("actor_role"));
      item.put("at", rs.getObject("occurred_at", java.time.OffsetDateTime.class).toInstant().toString());
      return item;
    }, applicationId);
  }

  private void insertHistory(
      UUID applicationId,
      String from,
      String to,
      String comment,
      UserRecord actor,
      Instant occurredAt) {
    jdbc.update(
        "insert into application_history "
            + "(application_id, from_status, to_status, comment, actor_id, actor_role, occurred_at) "
            + "values (?, ?, ?, ?, ?, ?, ?)",
        applicationId, from, to, comment, actor.id(), actor.role(), timestamp(occurredAt));
  }

  private ApplicationRecord require(UUID id) {
    return findById(id).orElseThrow(() -> new IllegalStateException("Application disappeared: " + id));
  }

  private static void requireUpdated(int updated) {
    if (updated == 0) throw new StaleApplicationVersionException();
  }

  private static Timestamp timestamp(Instant instant) {
    return Timestamp.from(instant);
  }

  private String json(ApplicationPayload payload) {
    return payloadCodec.encode(payload);
  }

  private ApplicationPayload payload(String json) {
    return payloadCodec.decode(json);
  }
}
