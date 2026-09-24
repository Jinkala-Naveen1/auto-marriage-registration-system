package com.automarriage.persistence;

import com.automarriage.evidence.ApplicationEvidence;
import com.automarriage.evidence.ApplicationStateConflictException;
import com.automarriage.evidence.EvidencePolicy;
import com.automarriage.evidence.EvidenceRepository;
import com.automarriage.evidence.EvidenceStatus;
import com.automarriage.evidence.EvidenceType;
import com.automarriage.evidence.StaleEvidenceVersionException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JdbcEvidenceRepository implements EvidenceRepository {
  private static final String SELECT = "select id, application_id, evidence_type, original_filename, "
      + "document_reference, status, registrar_note, version, created_at, updated_at, storage_reference, "
      + "sha256, detected_media_type, size_bytes, processing_status "
      + "from application_documents ";

  private final JdbcTemplate jdbc;

  public JdbcEvidenceRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void lockApplication(UUID applicationId) {
    jdbc.queryForList("select id from marriage_applications where id = ? for update", UUID.class,
        applicationId);
  }

  @Override
  public List<ApplicationEvidence> findAll(UUID applicationId) {
    return jdbc.query(SELECT + "where application_id = ? order by evidence_type", this::evidence, applicationId);
  }

  @Override
  public Optional<ApplicationEvidence> find(UUID applicationId, EvidenceType type) {
    return jdbc.query(SELECT + "where application_id = ? and evidence_type = ?", this::evidence,
        applicationId, type.name()).stream().findFirst();
  }

  @Override
  @Transactional
  public ApplicationEvidence store(UUID applicationId, EvidenceType type, String filename,
      String publicReference, String storageReference, String sha256, String detectedMediaType,
      long sizeBytes, long expectedVersion, Instant now) {
    if (storageReference == null || storageReference.isBlank() || sha256 == null
        || !sha256.matches("[0-9a-f]{64}") || sizeBytes <= 0) {
      throw new IllegalArgumentException("Invalid stored document metadata");
    }
    ApplicationEvidence provided = provide(applicationId, type, filename, publicReference,
        expectedVersion, now);
    jdbc.update("update application_documents set storage_reference = ?, sha256 = ?, "
            + "detected_media_type = ?, size_bytes = ?, processing_status = 'STORED' where id = ?",
        storageReference, sha256, detectedMediaType, sizeBytes, provided.id());
    return require(applicationId, type);
  }

  @Override
  @Transactional
  public ApplicationEvidence delete(UUID applicationId, EvidenceType type, long expectedVersion) {
    lockInState(applicationId, "DRAFT", "CORRECTION_REQUESTED");
    ApplicationEvidence existing = find(applicationId, type)
        .orElseThrow(StaleEvidenceVersionException::new);
    int changed = jdbc.update("delete from application_documents where application_id = ? "
            + "and evidence_type = ? and version = ?",
        applicationId, type.name(), expectedVersion);
    if (changed != 1) classifyCitizenMutation(applicationId, type, expectedVersion);
    return existing;
  }

  @Override
  @Transactional
  public ApplicationEvidence provide(UUID applicationId, EvidenceType type, String filename, String reference,
      long expectedVersion, Instant now) {
    Objects.requireNonNull(applicationId, "applicationId");
    Objects.requireNonNull(type, "type");
    filename = EvidencePolicy.safeFilename(filename);
    requireReference(reference);
    Objects.requireNonNull(now, "now");
    if (expectedVersion < 0) {
      throw new IllegalArgumentException("expectedVersion must not be negative");
    }
    lockInState(applicationId, "DRAFT", "CORRECTION_REQUESTED");

    int changed = expectedVersion == 0 ? insert(applicationId, type, filename, reference, now)
        : replace(applicationId, type, filename, reference, expectedVersion, now);
    if (changed != 1) {
      classifyCitizenMutation(applicationId, type, expectedVersion);
    }
    jdbc.update("delete from application_declarations where application_id = ? and exists "
            + "(select 1 from marriage_applications where id = ? and status = 'CORRECTION_REQUESTED')",
        applicationId, applicationId);
    return require(applicationId, type);
  }

  @Override
  @Transactional
  public ApplicationEvidence review(UUID applicationId, EvidenceType type, EvidenceStatus target, String note,
      long expectedVersion, Instant now) {
    Objects.requireNonNull(applicationId, "applicationId");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(target, "target");
    Objects.requireNonNull(now, "now");
    if (expectedVersion <= 0) {
      throw new IllegalArgumentException("expectedVersion must be positive");
    }
    if (target != EvidenceStatus.ACCEPTED && target != EvidenceStatus.CORRECTION_REQUIRED) {
      throw new IllegalArgumentException("Review target must be ACCEPTED or CORRECTION_REQUIRED");
    }
    lockInState(applicationId, "SUBMITTED");

    var changed = jdbc.update("update application_documents set status = ?, registrar_note = ?, "
            + "version = version + 1, updated_at = ? where application_id = ? and evidence_type = ? "
            + "and version = ? and exists (select 1 from marriage_applications "
            + "where id = ? and status = 'SUBMITTED')",
        target.name(), note, Timestamp.from(now), applicationId, type.name(), expectedVersion, applicationId);
    if (changed != 1) {
      classifyReviewerMutation(applicationId, type, expectedVersion);
    }
    return require(applicationId, type);
  }

  @Override
  @Transactional
  public ApplicationEvidence updateProcessingStatus(
      UUID applicationId, EvidenceType type, String processingStatus, UUID ocrResultId) {
    jdbc.update("update application_documents set processing_status = ?, ocr_result_id = ? "
            + "where application_id = ? and evidence_type = ?",
        processingStatus, ocrResultId, applicationId, type.name());
    return require(applicationId, type);
  }

  private int insert(UUID applicationId, EvidenceType type, String filename, String reference, Instant now) {
    return jdbc.update("insert into application_documents "
            + "(id, application_id, evidence_type, original_filename, document_reference, status, "
            + "registrar_note, version, created_at, updated_at) "
            + "select ?, id, ?, ?, ?, 'PROVIDED', null, 1, ?, ? from marriage_applications "
            + "where id = ? and status in ('DRAFT', 'CORRECTION_REQUESTED') "
            + "on conflict (application_id, evidence_type) do nothing",
        UUID.randomUUID(), type.name(), filename, reference, Timestamp.from(now), Timestamp.from(now), applicationId);
  }

  private int replace(UUID applicationId, EvidenceType type, String filename, String reference,
      long expectedVersion, Instant now) {
    return jdbc.update("update application_documents set original_filename = ?, document_reference = ?, "
            + "status = 'PROVIDED', registrar_note = null, version = version + 1, updated_at = ? "
            + "where application_id = ? and evidence_type = ? and version = ? and exists "
            + "(select 1 from marriage_applications where id = ? "
            + "and status in ('DRAFT', 'CORRECTION_REQUESTED'))",
        filename, reference, Timestamp.from(now), applicationId, type.name(), expectedVersion, applicationId);
  }

  private void classifyCitizenMutation(UUID applicationId, EvidenceType type, long expectedVersion) {
    if (!inState(applicationId, "DRAFT", "CORRECTION_REQUESTED")) {
      throw new ApplicationStateConflictException();
    }
    throw new StaleEvidenceVersionException();
  }

  private void classifyReviewerMutation(UUID applicationId, EvidenceType type, long expectedVersion) {
    if (!inState(applicationId, "SUBMITTED")) {
      throw new ApplicationStateConflictException();
    }
    throw new StaleEvidenceVersionException();
  }

  private boolean inState(UUID applicationId, String... states) {
    return jdbc.queryForList("select status from marriage_applications where id = ?", String.class, applicationId)
        .stream().anyMatch(status -> java.util.Arrays.asList(states).contains(status));
  }

  private void lockInState(UUID applicationId, String... states) {
    var locked = jdbc.queryForList("select status from marriage_applications where id = ? for update",
        String.class, applicationId);
    if (locked.stream().noneMatch(status -> java.util.Arrays.asList(states).contains(status))) {
      throw new ApplicationStateConflictException();
    }
  }

  private ApplicationEvidence require(UUID applicationId, EvidenceType type) {
    return jdbc.query(SELECT + "where application_id = ? and evidence_type = ?", this::evidence,
        applicationId, type.name()).stream().findFirst()
        .orElseThrow(() -> new IllegalStateException("Evidence disappeared for application: " + applicationId));
  }

  private ApplicationEvidence evidence(ResultSet rs, int rowNumber) throws SQLException {
    return new ApplicationEvidence(
        rs.getObject("id", UUID.class),
        rs.getObject("application_id", UUID.class),
        EvidenceType.valueOf(rs.getString("evidence_type")),
        rs.getString("original_filename"),
        rs.getString("document_reference"),
        EvidenceStatus.valueOf(rs.getString("status")),
        rs.getString("registrar_note"),
        rs.getLong("version"),
        rs.getObject("created_at", java.time.OffsetDateTime.class).toInstant(),
        rs.getObject("updated_at", java.time.OffsetDateTime.class).toInstant(),
        rs.getString("storage_reference"),
        rs.getString("sha256"),
        rs.getString("detected_media_type"),
        rs.getObject("size_bytes", Long.class),
        rs.getString("processing_status"));
  }

  private static void requireReference(String reference) {
    if (reference == null || !reference.matches("[A-Za-z0-9_-]{1,128}")) {
      throw new IllegalArgumentException("reference must be an opaque identifier");
    }
  }
}
