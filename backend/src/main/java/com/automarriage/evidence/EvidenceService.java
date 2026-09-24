package com.automarriage.evidence;

import com.automarriage.auth.AuthenticatedPrincipal;
import com.automarriage.persistence.ApplicationRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EvidenceService {
  private final ApplicationRepository applications;
  private final EvidenceRepository evidence;
  private final SecureEvidenceReferenceGenerator references;
  private final Clock clock;

  public EvidenceService(
      ApplicationRepository applications,
      EvidenceRepository evidence,
      SecureEvidenceReferenceGenerator references,
      Clock clock) {
    this.applications = applications;
    this.evidence = evidence;
    this.references = references;
    this.clock = clock;
  }

  public List<EvidenceResponse> list(AuthenticatedPrincipal principal, UUID applicationId) {
    var application = ownedApplication(principal, applicationId);
    return evidence.findAll(application.id()).stream().map(EvidenceService::response).toList();
  }

  public EvidenceResponse provide(
      AuthenticatedPrincipal principal,
      UUID applicationId,
      EvidenceType type,
      ProvideEvidenceRequest request) {
    var application = ownedApplication(principal, applicationId);
    if (request == null || type == null || request.expectedVersion() < 0) {
      throw invalidMetadata();
    }
    String filename = EvidencePolicy.safeFilename(request.originalFilename());
    var updated = evidence.provide(application.id(), type, filename, references.generate(),
        request.expectedVersion(), Instant.now(clock));
    return response(updated);
  }

  public EvidenceResponse review(
      AuthenticatedPrincipal principal,
      UUID applicationId,
      EvidenceType type,
      ReviewEvidenceRequest request) {
    var application = reviewableApplication(principal, applicationId);
    if (request == null || type == null || request.status() == null || request.expectedVersion() <= 0
        || (request.status() != EvidenceStatus.ACCEPTED
            && request.status() != EvidenceStatus.CORRECTION_REQUIRED)) {
      throw invalidMetadata();
    }
    String note = request.note();
    if (request.status() == EvidenceStatus.CORRECTION_REQUIRED) {
      if (note == null || note.isBlank()) {
        throw new EvidenceException("EVIDENCE_CORRECTION_NOTE_REQUIRED",
            "A correction-required evidence item needs a registrar note");
      }
      note = note.trim();
      if (note.length() > 1000) {
        throw invalidMetadata();
      }
    } else {
      note = null;
    }
    return response(evidence.review(application.id(), type, request.status(), note,
        request.expectedVersion(), Instant.now(clock)));
  }

  public void requireCorrectionReady(UUID applicationId) {
    evidence.lockApplication(applicationId);
    boolean hasCorrection = evidence.findAll(applicationId).stream()
        .anyMatch(item -> item.status() == EvidenceStatus.CORRECTION_REQUIRED
            && item.registrarNote() != null && !item.registrarNote().isBlank());
    if (!hasCorrection) {
      throw new EvidenceException("EVIDENCE_REVIEW_INCOMPLETE",
          "At least one evidence item must require correction");
    }
  }

  public void requireApprovalReady(UUID applicationId) {
    evidence.lockApplication(applicationId);
    new EvidencePolicy().requireApprovalReady(evidence.findAll(applicationId));
  }

  private com.automarriage.persistence.ApplicationRecord ownedApplication(
      AuthenticatedPrincipal principal, UUID applicationId) {
    if (principal == null || !"CITIZEN".equals(principal.role())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Role not permitted");
    }
    if (applicationId == null) {
      throw notFound();
    }
    return applications.findById(applicationId)
        .filter(application -> application.ownerId().equals(principal.userId()))
        .orElseThrow(EvidenceService::notFound);
  }

  private com.automarriage.persistence.ApplicationRecord reviewableApplication(
      AuthenticatedPrincipal principal, UUID applicationId) {
    if (principal == null || !"REGISTRAR".equals(principal.role())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Role not permitted");
    }
    if (applicationId == null) {
      throw notFound();
    }
    return applications.findById(applicationId).orElseThrow(EvidenceService::notFound);
  }

  private static EvidenceResponse response(ApplicationEvidence value) {
    return new EvidenceResponse(
        value.type(), value.originalFilename(), value.reference(), value.status(), value.registrarNote(),
        value.version(), value.createdAt(), value.updatedAt(), value.processingStatus());
  }

  private static EvidenceException invalidMetadata() {
    return new EvidenceException("EVIDENCE_METADATA_INVALID", "Evidence metadata is invalid");
  }

  private static ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found");
  }
}
