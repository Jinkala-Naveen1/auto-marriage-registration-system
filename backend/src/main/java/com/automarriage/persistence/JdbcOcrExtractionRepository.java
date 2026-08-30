package com.automarriage.persistence;

import com.automarriage.ocr.ExtractedField;
import com.automarriage.ocr.OcrDocumentKind;
import com.automarriage.ocr.OcrExtraction;
import com.automarriage.ocr.OcrExtractionRepository;
import com.automarriage.ocr.OcrExtractionStatus;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcOcrExtractionRepository implements OcrExtractionRepository {
  private static final String SELECT = "select id, application_id, owner_id, document_kind, witness_id, "
      + "original_filename, document_reference, raw_text, fields_json, status, engine_version, parser_version, "
      + "created_at, confirmed_at, confirmed_values_json, source_application_version, resulting_application_version "
      + "from ocr_extractions ";
  private static final TypeReference<Map<String, ExtractedField>> FIELDS = new TypeReference<>() {};
  private static final TypeReference<Map<String, String>> VALUES = new TypeReference<>() {};
  private final JdbcTemplate jdbc;
  private final ObjectMapper json;

  public JdbcOcrExtractionRepository(JdbcTemplate jdbc, ObjectMapper json) {
    this.jdbc = jdbc;
    this.json = json;
  }

  @Override public OcrExtraction save(OcrExtraction value) {
    jdbc.update("insert into ocr_extractions (id, application_id, owner_id, document_kind, witness_id, "
            + "original_filename, document_reference, raw_text, fields_json, status, engine_version, parser_version, created_at) "
            + "values (?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?)",
        value.id(), value.applicationId(), value.ownerId(), value.documentKind().name(), value.witnessId(),
        value.originalFilename(), value.documentReference(), value.rawText(), write(value.fields()),
        value.status().name(), value.engineVersion(), value.parserVersion(), Timestamp.from(value.createdAt()));
    return value;
  }

  @Override public Optional<OcrExtraction> findOwned(UUID applicationId, UUID ownerId, UUID extractionId) {
    return jdbc.query(SELECT + "where application_id = ? and owner_id = ? and id = ?", this::map,
        applicationId, ownerId, extractionId).stream().findFirst();
  }

  @Override public boolean markConfirmed(UUID extractionId, UUID applicationId, long sourceVersion,
      long resultingVersion, Map<String, String> confirmedValues, Instant confirmedAt) {
    return jdbc.update("update ocr_extractions set status = 'CONFIRMED', confirmed_at = ?, "
            + "confirmed_values_json = ?::jsonb, source_application_version = ?, resulting_application_version = ? "
            + "where id = ? and application_id = ? and status = 'COMPLETED'",
        Timestamp.from(confirmedAt), write(confirmedValues), sourceVersion, resultingVersion,
        extractionId, applicationId) == 1;
  }

  private OcrExtraction map(ResultSet rs, int row) throws SQLException {
    Timestamp confirmed = rs.getTimestamp("confirmed_at");
    String confirmedJson = rs.getString("confirmed_values_json");
    return new OcrExtraction(rs.getObject("id", UUID.class), rs.getObject("application_id", UUID.class),
        rs.getObject("owner_id", UUID.class), OcrDocumentKind.valueOf(rs.getString("document_kind")),
        rs.getObject("witness_id", UUID.class), rs.getString("original_filename"),
        rs.getString("document_reference"), rs.getString("raw_text"), read(rs.getString("fields_json"), FIELDS),
        OcrExtractionStatus.valueOf(rs.getString("status")), rs.getString("engine_version"),
        rs.getString("parser_version"), rs.getTimestamp("created_at").toInstant(),
        confirmed == null ? null : confirmed.toInstant(), confirmedJson == null ? null : read(confirmedJson, VALUES),
        nullableLong(rs, "source_application_version"), nullableLong(rs, "resulting_application_version"));
  }

  private static Long nullableLong(ResultSet rs, String column) throws SQLException {
    long value = rs.getLong(column);
    return rs.wasNull() ? null : value;
  }

  private String write(Object value) {
    try { return json.writeValueAsString(value); }
    catch (JsonProcessingException failure) { throw new IllegalArgumentException("OCR JSON is invalid", failure); }
  }

  private <T> T read(String value, TypeReference<T> type) {
    try { return json.readValue(value, type); }
    catch (JsonProcessingException failure) { throw new IllegalStateException("Stored OCR JSON is invalid", failure); }
  }
}
