package com.automarriage.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JdbcCertificateRepository implements CertificateRepository {
  private static final String SELECT_CERTIFICATE =
      "select id, application_id, certificate_number, verification_code, generated_at, draft "
          + "from certificates ";

  private final JdbcTemplate jdbc;

  public JdbcCertificateRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional
  public CertificateRecord createDraft(UUID applicationId) {
    var id = UUID.randomUUID();
    var suffix = compactUuid(UUID.randomUUID());
    jdbc.update(
        "insert into certificates "
            + "(id, application_id, certificate_number, verification_code, generated_at, draft) "
            + "values (?, ?, ?, ?, ?, true) on conflict (application_id) do nothing",
        id,
        applicationId,
        "DRAFT-CERT-" + suffix,
        compactUuid(UUID.randomUUID()).substring(0, 12),
        Timestamp.from(Instant.now()));
    return findByApplicationId(applicationId)
        .orElseThrow(() -> new IllegalStateException(
            "Certificate was not created for application: " + applicationId));
  }

  @Override
  public Optional<CertificateRecord> findByApplicationId(UUID applicationId) {
    return jdbc.query(
        SELECT_CERTIFICATE + "where application_id = ?", this::certificate, applicationId)
        .stream().findFirst();
  }

  @Override
  public Optional<CertificateRecord> findByVerificationCode(String verificationCode) {
    return jdbc.query(
        SELECT_CERTIFICATE + "where verification_code = ?", this::certificate, verificationCode)
        .stream().findFirst();
  }

  private CertificateRecord certificate(ResultSet rs, int rowNumber) throws SQLException {
    return new CertificateRecord(
        rs.getObject("id", UUID.class),
        rs.getObject("application_id", UUID.class),
        rs.getString("certificate_number"),
        rs.getString("verification_code"),
        rs.getObject("generated_at", java.time.OffsetDateTime.class).toInstant(),
        rs.getBoolean("draft"));
  }

  private static String compactUuid(UUID id) {
    return id.toString().replace("-", "").toUpperCase(Locale.ROOT);
  }
}
