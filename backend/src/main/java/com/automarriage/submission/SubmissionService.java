package com.automarriage.submission;

import com.automarriage.api.ApplicationHistoryItem;
import com.automarriage.api.ApplicationResponse;
import com.automarriage.evidence.DeclarationRepository;
import com.automarriage.evidence.EvidenceRepository;
import com.automarriage.lifecycle.ApplicationLifecycle;
import com.automarriage.persistence.ApplicationRecord;
import com.automarriage.persistence.ApplicationRepository;
import com.automarriage.persistence.IdempotencyRecord;
import com.automarriage.persistence.IdempotencyRepository;
import com.automarriage.persistence.StaleApplicationVersionException;
import com.automarriage.persistence.UserRecord;
import com.automarriage.snapshot.SubmissionSnapshotService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SubmissionService {
  static final String OPERATION = "SUBMIT_APPLICATION";

  private final ApplicationRepository applications;
  private final IdempotencyRepository idempotency;
  private final EvidenceRepository evidence;
  private final DeclarationRepository declarations;
  private final SubmissionReadinessService readiness;
  private final ApplicationLifecycle lifecycle;
  private final SubmissionSnapshotService snapshots;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public SubmissionService(
      ApplicationRepository applications,
      IdempotencyRepository idempotency,
      EvidenceRepository evidence,
      DeclarationRepository declarations,
      SubmissionReadinessService readiness,
      ApplicationLifecycle lifecycle,
      SubmissionSnapshotService snapshots,
      ObjectMapper objectMapper,
      Clock clock) {
    this.applications = applications;
    this.idempotency = idempotency;
    this.evidence = evidence;
    this.declarations = declarations;
    this.readiness = readiness;
    this.lifecycle = lifecycle;
    this.snapshots = snapshots;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  @Transactional
  public ApplicationResponse submit(
      UserRecord actor, UUID applicationId, long expectedVersion, String idempotencyKey) {
    requireCitizen(actor);
    var fingerprint = fingerprint(actor.id(), applicationId, expectedVersion);
    idempotency.lock(actor.id(), OPERATION, idempotencyKey);
    var existing = idempotency.find(actor.id(), OPERATION, idempotencyKey);
    if (existing.isPresent()) {
      return replay(existing.orElseThrow(), fingerprint);
    }

    var application = applications.findById(applicationId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
    if (!application.ownerId().equals(actor.id())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your application");
    }
    if (application.version() != expectedVersion) {
      throw new StaleApplicationVersionException();
    }
    lifecycle.requireAllowed(application.status(), "SUBMITTED", actor.role());
    var submittedEvidence = evidence.findAll(applicationId);
    var submittedDeclarations = declarations.findAll(applicationId);
    readiness.requireReady(application.payload().draft(), submittedEvidence, submittedDeclarations);

    var now = Instant.now(clock);
    idempotency.reserve(
        actor.id(), OPERATION, idempotencyKey, fingerprint, applicationId, now);
    var transitioned = applications.transition(
        applicationId,
        expectedVersion,
        application.status(),
        "SUBMITTED",
        "Submitted by citizen",
        actor,
        now);
    snapshots.capture(transitioned, submittedEvidence, submittedDeclarations, actor.id(), now);
    var response = response(transitioned);
    idempotency.complete(
        actor.id(), OPERATION, idempotencyKey, applicationId, response.version(), json(response), now);
    return response;
  }

  private ApplicationResponse replay(IdempotencyRecord record, String fingerprint) {
    if (!MessageDigest.isEqual(
        record.fingerprint().getBytes(StandardCharsets.UTF_8),
        fingerprint.getBytes(StandardCharsets.UTF_8))) {
      throw new IdempotencyKeyReusedException();
    }
    if (!"COMPLETED".equals(record.state()) || record.responseJson() == null) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Submission is already in progress");
    }
    try {
      return objectMapper.readValue(record.responseJson(), ApplicationResponse.class);
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("Stored submission response is invalid", exception);
    }
  }

  private String json(ApplicationResponse response) {
    try {
      return objectMapper.writeValueAsString(response);
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("Submission response cannot be serialized", exception);
    }
  }

  private static String fingerprint(UUID actorId, UUID applicationId, long expectedVersion) {
    var source = OPERATION + "\n" + actorId + "\n" + applicationId + "\n" + expectedVersion;
    try {
      return HexFormat.of().formatHex(
          MessageDigest.getInstance("SHA-256").digest(source.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is unavailable", exception);
    }
  }

  private static void requireCitizen(UserRecord actor) {
    if (!"CITIZEN".equals(actor.role())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Role not permitted");
    }
  }

  private static ApplicationResponse response(ApplicationRecord record) {
    return new ApplicationResponse(
        record.id(), record.applicationNumber(), record.ownerId(), record.status(),
        record.payload().draft(), record.version(), record.createdAt(), record.updatedAt(),
        record.history().stream().map(SubmissionService::history).toList());
  }

  private static ApplicationHistoryItem history(Map<String, Object> item) {
    Object at = item.get("at");
    return new ApplicationHistoryItem(
        string(item.get("from")), string(item.get("to")), string(item.get("comment")),
        string(item.get("actorRole")), at == null ? null : Instant.parse(at.toString()));
  }

  private static String string(Object value) {
    return value == null ? null : value.toString();
  }
}
