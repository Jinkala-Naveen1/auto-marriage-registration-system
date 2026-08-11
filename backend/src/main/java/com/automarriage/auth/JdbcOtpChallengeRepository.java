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
public class JdbcOtpChallengeRepository implements OtpChallengeRepository {
  private static final String SELECT = "select id, mobile_number, request_source_key, client_type, otp_hash, "
      + "provider_reference, state, failed_attempts, created_at, expires_at, last_sent_at, "
      + "verified_at, version from otp_challenges ";

  private final JdbcTemplate jdbc;

  public JdbcOtpChallengeRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional
  public OtpChallenge create(OtpChallenge challenge) {
    jdbc.update("insert into otp_challenges (id, mobile_number, request_source_key, client_type, otp_hash, "
            + "provider_reference, state, failed_attempts, created_at, expires_at, last_sent_at, "
            + "verified_at, version) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        challenge.id(), challenge.mobileNumber(), challenge.requestSourceKey(), challenge.clientType().name(),
        challenge.otpHash(),
        challenge.providerReference(), challenge.state(), challenge.failedAttempts(),
        timestamp(challenge.createdAt()), timestamp(challenge.expiresAt()), timestamp(challenge.lastSentAt()),
        timestamp(challenge.verifiedAt()), challenge.version());
    return require(challenge.id());
  }

  @Override
  @Transactional
  public Optional<OtpChallenge> createIfAllowed(
      String mobileNumber,
      String requestSourceKey,
      Instant cooldownExclusiveBoundary,
      Instant rateLimitExclusiveBoundary,
      int maximumChallenges,
      java.util.function.Supplier<OtpChallenge> challengeFactory) {
    lockScopes(mobileNumber, requestSourceKey);
    if (countCreatedAfterMobile(mobileNumber, cooldownExclusiveBoundary) > 0
        || countCreatedAfterMobile(mobileNumber, rateLimitExclusiveBoundary) >= maximumChallenges
        || countCreatedAfterSource(requestSourceKey, rateLimitExclusiveBoundary)
            >= maximumChallenges) {
      return Optional.empty();
    }
    return Optional.of(create(challengeFactory.get()));
  }

  @Override
  public Optional<OtpChallenge> find(UUID id) {
    return jdbc.query(SELECT + "where id = ?", this::map, id).stream().findFirst();
  }

  @Override
  @Transactional
  public OtpChallenge recordFailure(UUID id, long expectedVersion, int maximumAttempts, Instant at) {
    int updated = jdbc.update("update otp_challenges set failed_attempts = failed_attempts + 1, "
            + "state = case when failed_attempts + 1 >= ? then 'LOCKED' else 'PENDING' end, "
            + "version = version + 1 where id = ? and version = ? and state = 'PENDING' "
            + "and expires_at > ?",
        maximumAttempts, id, expectedVersion, timestamp(at));
    requireUpdated(updated);
    return require(id);
  }

  @Override
  @Transactional
  public OtpChallenge recordFailureAtomically(UUID id, int maximumAttempts, Instant at) {
    int updated = jdbc.update("update otp_challenges set failed_attempts = failed_attempts + 1, "
            + "state = case when failed_attempts + 1 >= ? then 'LOCKED' else 'PENDING' end, "
            + "version = version + 1 where id = ? and state = 'PENDING' and expires_at > ?",
        maximumAttempts, id, timestamp(at));
    requireUpdated(updated);
    return require(id);
  }

  @Override
  @Transactional
  public OtpChallenge consume(UUID id, long expectedVersion, Instant verifiedAt) {
    int updated = jdbc.update("update otp_challenges set state = 'VERIFIED', verified_at = ?, "
            + "version = version + 1 where id = ? and version = ? and state = 'PENDING' "
            + "and expires_at > ?",
        timestamp(verifiedAt), id, expectedVersion, timestamp(verifiedAt));
    requireUpdated(updated);
    return require(id);
  }

  @Override
  public long countCreatedSince(String mobileNumber, Instant since) {
    return jdbc.queryForObject("select count(*) from otp_challenges where mobile_number = ? "
        + "and created_at >= ?", Long.class, mobileNumber, timestamp(since));
  }

  private long countCreatedAfterMobile(String mobileNumber, Instant boundary) {
    return jdbc.queryForObject("select count(*) from otp_challenges where mobile_number = ? "
        + "and created_at > ?", Long.class, mobileNumber, timestamp(boundary));
  }

  private long countCreatedAfterSource(String requestSourceKey, Instant boundary) {
    return jdbc.queryForObject("select count(*) from otp_challenges where request_source_key = ? "
        + "and created_at > ?", Long.class, requestSourceKey, timestamp(boundary));
  }

  private void lockScopes(String mobileNumber, String requestSourceKey) {
    var scopes = java.util.stream.Stream.of("mobile:" + mobileNumber, "source:" + requestSourceKey)
        .sorted()
        .toList();
    for (String scope : scopes) {
      jdbc.queryForObject("select pg_advisory_xact_lock(hashtext(?))", Object.class, scope);
    }
  }

  private OtpChallenge require(UUID id) {
    return find(id).orElseThrow(() -> new IllegalStateException("OTP challenge disappeared: " + id));
  }

  private OtpChallenge map(ResultSet rs, int rowNumber) throws SQLException {
    var verifiedAt = rs.getObject("verified_at", java.time.OffsetDateTime.class);
    return new OtpChallenge(
        rs.getObject("id", UUID.class),
        rs.getString("mobile_number"),
        rs.getString("request_source_key"),
        ClientType.valueOf(rs.getString("client_type")),
        rs.getString("otp_hash"),
        rs.getString("provider_reference"),
        rs.getString("state"),
        rs.getInt("failed_attempts"),
        instant(rs, "created_at"),
        instant(rs, "expires_at"),
        instant(rs, "last_sent_at"),
        verifiedAt == null ? null : verifiedAt.toInstant(),
        rs.getLong("version"));
  }

  private static Instant instant(ResultSet rs, String column) throws SQLException {
    return rs.getObject(column, java.time.OffsetDateTime.class).toInstant();
  }

  private static Timestamp timestamp(Instant instant) {
    return instant == null ? null : Timestamp.from(instant);
  }

  private static void requireUpdated(int updated) {
    if (updated != 1) throw new IllegalStateException("OTP challenge state changed concurrently");
  }
}
