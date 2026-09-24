package com.automarriage.persistence;

import com.automarriage.evidence.EvidenceType;
import com.automarriage.ocr.DocumentExtractionRepository;
import com.automarriage.ocr.ExtractedFields;
import com.automarriage.ocr.StoredExtraction;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JdbcDocumentExtractionRepository implements DocumentExtractionRepository {
  private final JdbcTemplate jdbc;

  public JdbcDocumentExtractionRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional
  public void save(UUID id, UUID applicationId, EvidenceType type, ExtractedFields fields, Instant createdAt) {
    jdbc.update(
        "insert into document_extraction_results (id, application_id, evidence_type, legal_name, "
            + "date_of_birth, identity_value, address_line1, city, state, postal_code, marriage_date, "
            + "venue, place, created_at) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
            + "on conflict (application_id, evidence_type) do update set "
            + "id = excluded.id, legal_name = excluded.legal_name, date_of_birth = excluded.date_of_birth, "
            + "identity_value = excluded.identity_value, address_line1 = excluded.address_line1, "
            + "city = excluded.city, state = excluded.state, postal_code = excluded.postal_code, "
            + "marriage_date = excluded.marriage_date, venue = excluded.venue, place = excluded.place, "
            + "created_at = excluded.created_at",
        id, applicationId, type.name(), fields.legalName(), date(fields.dateOfBirth()),
        fields.identityValue(), fields.addressLine1(), fields.city(), fields.state(), fields.postalCode(),
        date(fields.marriageDate()), fields.venue(), fields.place(), Timestamp.from(createdAt));
  }

  @Override
  public Optional<StoredExtraction> find(UUID applicationId, EvidenceType type) {
    return jdbc.query(
        "select id, legal_name, date_of_birth, identity_value, address_line1, city, state, "
            + "postal_code, marriage_date, venue, place, created_at from document_extraction_results "
            + "where application_id = ? and evidence_type = ?",
        this::extraction, applicationId, type.name()).stream().findFirst();
  }

  private StoredExtraction extraction(ResultSet rs, int rowNumber) throws SQLException {
    var fields = new ExtractedFields(
        rs.getString("legal_name"), localDate(rs, "date_of_birth"), rs.getString("identity_value"),
        rs.getString("address_line1"), rs.getString("city"), rs.getString("state"),
        rs.getString("postal_code"), localDate(rs, "marriage_date"), rs.getString("venue"),
        rs.getString("place"));
    return new StoredExtraction(rs.getObject("id", UUID.class), fields,
        rs.getObject("created_at", OffsetDateTime.class).toInstant());
  }

  private static Date date(LocalDate value) {
    return value == null ? null : Date.valueOf(value);
  }

  private static LocalDate localDate(ResultSet rs, String column) throws SQLException {
    Date value = rs.getDate(column);
    return value == null ? null : value.toLocalDate();
  }
}
