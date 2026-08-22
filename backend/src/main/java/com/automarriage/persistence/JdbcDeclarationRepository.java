package com.automarriage.persistence;

import com.automarriage.evidence.ApplicationDeclaration;
import com.automarriage.evidence.ApplicationStateConflictException;
import com.automarriage.evidence.DeclarationRepository;
import com.automarriage.evidence.DeclarationType;
import com.automarriage.evidence.EvidenceException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JdbcDeclarationRepository implements DeclarationRepository {
  private static final String SELECT = "select application_id, declaration_type, accepted_by, accepted_at, version "
      + "from application_declarations ";

  private final JdbcTemplate jdbc;

  public JdbcDeclarationRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public List<ApplicationDeclaration> findAll(UUID applicationId) {
    return jdbc.query(SELECT + "where application_id = ? order by declaration_type", this::declaration,
        applicationId);
  }

  @Override
  @Transactional
  public List<ApplicationDeclaration> acceptAll(UUID applicationId, UUID citizenId,
      Set<DeclarationType> types, Instant now) {
    Objects.requireNonNull(applicationId, "applicationId");
    Objects.requireNonNull(citizenId, "citizenId");
    Objects.requireNonNull(types, "types");
    Objects.requireNonNull(now, "now");
    if (!types.equals(DeclarationType.required())) {
      throw new EvidenceException("DECLARATION_REQUIRED", "All required declarations must be accepted");
    }
    if (!isCitizenWritable(applicationId)) {
      throw new ApplicationStateConflictException();
    }

    for (var type : types.stream().sorted(Comparator.comparing(Enum::name)).toList()) {
      jdbc.update("insert into application_declarations "
              + "(application_id, declaration_type, accepted_by, accepted_at, version) "
              + "values (?, ?, ?, ?, 1) on conflict (application_id, declaration_type) do update "
              + "set accepted_by = excluded.accepted_by, accepted_at = excluded.accepted_at, "
              + "version = application_declarations.version + 1",
          applicationId, type.name(), citizenId, Timestamp.from(now));
    }
    return findAll(applicationId);
  }

  @Override
  @Transactional
  public int invalidateAll(UUID applicationId) {
    return jdbc.update("delete from application_declarations where application_id = ?", applicationId);
  }

  private boolean isCitizenWritable(UUID applicationId) {
    return jdbc.queryForList("select status from marriage_applications where id = ? for update", String.class,
        applicationId).stream().anyMatch(status -> status.equals("DRAFT")
            || status.equals("CORRECTION_REQUESTED"));
  }

  private ApplicationDeclaration declaration(ResultSet rs, int rowNumber) throws SQLException {
    return new ApplicationDeclaration(
        rs.getObject("application_id", UUID.class),
        DeclarationType.valueOf(rs.getString("declaration_type")),
        rs.getObject("accepted_by", UUID.class),
        rs.getObject("accepted_at", java.time.OffsetDateTime.class).toInstant(),
        rs.getLong("version"));
  }
}
