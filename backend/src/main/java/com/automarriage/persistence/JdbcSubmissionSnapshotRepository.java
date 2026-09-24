package com.automarriage.persistence;

import com.automarriage.draft.ApplicationDraft;
import com.automarriage.evidence.ApplicationDeclaration;
import com.automarriage.evidence.ApplicationEvidence;
import com.automarriage.evidence.DeclarationType;
import com.automarriage.evidence.EvidenceStatus;
import com.automarriage.evidence.EvidenceType;
import com.automarriage.snapshot.SubmissionSnapshot;
import com.automarriage.snapshot.SubmissionSnapshotDocument;
import com.automarriage.snapshot.SubmissionSnapshotRepository;
import com.automarriage.snapshot.SubmissionVersionSummary;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JdbcSubmissionSnapshotRepository implements SubmissionSnapshotRepository {
  private static final String SELECT_SNAPSHOT =
      "select id, application_id, submission_number, application_version, schema_version, draft, "
          + "submitted_at, submitted_by from application_submission_snapshots ";

  private final JdbcTemplate jdbc;
  private final ObjectMapper objectMapper;

  public JdbcSubmissionSnapshotRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
    this.jdbc = jdbc;
    this.objectMapper = objectMapper;
  }

  @Override
  @Transactional
  public SubmissionSnapshot create(
      ApplicationRecord application,
      List<ApplicationEvidence> evidence,
      List<ApplicationDeclaration> declarations,
      UUID submittedBy,
      Instant submittedAt) {
    var id = UUID.randomUUID();
    int inserted = jdbc.update(
        "insert into application_submission_snapshots "
            + "(id, application_id, submission_number, application_version, schema_version, draft, "
            + "submitted_at, submitted_by) "
            + "values (?, ?, (select coalesce(max(submission_number), 0) + 1 "
            + "  from application_submission_snapshots where application_id = ?), "
            + "?, ?, cast(? as jsonb), ?, ?) "
            + "on conflict (application_id, application_version) do nothing",
        id, application.id(), application.id(), application.version(),
        ApplicationDraft.CURRENT_SCHEMA_VERSION, json(application.payload().draft()),
        timestamp(submittedAt), submittedBy);

    if (inserted == 1) {
      for (var declaration : declarations) {
        jdbc.update(
            "insert into application_submission_declarations (snapshot_id, declaration_type) values (?, ?)",
            id, declaration.type().name());
      }
      for (var document : evidence) {
        if (document.storageReference() == null) {
          continue;
        }
        jdbc.update(
            "insert into application_submission_documents (id, snapshot_id, evidence_type, "
                + "original_filename, detected_media_type, size_bytes, sha256, storage_reference, "
                + "status, registrar_note, document_version) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            UUID.randomUUID(), id, document.type().name(), document.originalFilename(),
            document.detectedMediaType(), document.sizeBytes(), document.sha256(),
            document.storageReference(), document.status().name(), document.registrarNote(),
            document.version());
      }
    }
    return findByApplicationVersion(application.id(), application.version())
        .orElseThrow(() -> new IllegalStateException("Submission snapshot disappeared"));
  }

  @Override
  public Optional<SubmissionSnapshot> findLatest(UUID applicationId) {
    return jdbc.query(SELECT_SNAPSHOT
            + "where application_id = ? order by submission_number desc limit 1",
        this::snapshot, applicationId).stream().findFirst();
  }

  @Override
  public Optional<SubmissionSnapshot> findByNumber(UUID applicationId, int submissionNumber) {
    return jdbc.query(SELECT_SNAPSHOT + "where application_id = ? and submission_number = ?",
        this::snapshot, applicationId, submissionNumber).stream().findFirst();
  }

  @Override
  public List<SubmissionVersionSummary> listVersions(UUID applicationId) {
    return jdbc.query(
        "select submission_number, submitted_at from application_submission_snapshots "
            + "where application_id = ? order by submission_number desc",
        (rs, rowNumber) -> new SubmissionVersionSummary(
            rs.getInt("submission_number"), instant(rs, "submitted_at")),
        applicationId);
  }

  private Optional<SubmissionSnapshot> findByApplicationVersion(UUID applicationId, long applicationVersion) {
    return jdbc.query(SELECT_SNAPSHOT + "where application_id = ? and application_version = ?",
        this::snapshot, applicationId, applicationVersion).stream().findFirst();
  }

  private SubmissionSnapshot snapshot(ResultSet rs, int rowNumber) throws SQLException {
    var id = rs.getObject("id", UUID.class);
    return new SubmissionSnapshot(
        id,
        rs.getObject("application_id", UUID.class),
        rs.getInt("submission_number"),
        rs.getLong("application_version"),
        rs.getInt("schema_version"),
        draft(rs.getString("draft")),
        declarations(id),
        instant(rs, "submitted_at"),
        rs.getObject("submitted_by", UUID.class),
        documents(id));
  }

  private Set<DeclarationType> declarations(UUID snapshotId) {
    return Set.copyOf(jdbc.query(
        "select declaration_type from application_submission_declarations where snapshot_id = ?",
        (rs, rowNumber) -> DeclarationType.valueOf(rs.getString("declaration_type")), snapshotId));
  }

  private List<SubmissionSnapshotDocument> documents(UUID snapshotId) {
    return jdbc.query(
        "select evidence_type, original_filename, detected_media_type, size_bytes, sha256, "
            + "storage_reference, status, registrar_note, document_version "
            + "from application_submission_documents where snapshot_id = ? order by evidence_type",
        (rs, rowNumber) -> new SubmissionSnapshotDocument(
            EvidenceType.valueOf(rs.getString("evidence_type")),
            rs.getString("original_filename"),
            rs.getString("detected_media_type"),
            (Long) rs.getObject("size_bytes"),
            rs.getString("sha256"),
            rs.getString("storage_reference"),
            EvidenceStatus.valueOf(rs.getString("status")),
            rs.getString("registrar_note"),
            rs.getLong("document_version")),
        snapshotId);
  }

  private static Instant instant(ResultSet rs, String column) throws SQLException {
    return rs.getObject(column, OffsetDateTime.class).toInstant();
  }

  private static Timestamp timestamp(Instant instant) {
    return Timestamp.from(instant);
  }

  private String json(ApplicationDraft draft) {
    try {
      return objectMapper.writeValueAsString(draft);
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("Unable to encode submission snapshot draft", exception);
    }
  }

  private ApplicationDraft draft(String json) {
    try {
      return objectMapper.readValue(json, ApplicationDraft.class);
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("Invalid submission snapshot draft JSON", exception);
    }
  }
}
