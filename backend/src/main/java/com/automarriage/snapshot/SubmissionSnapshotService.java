package com.automarriage.snapshot;

import com.automarriage.auth.AuthenticatedPrincipal;
import com.automarriage.draft.IdentityMasker;
import com.automarriage.evidence.ApplicationDeclaration;
import com.automarriage.evidence.ApplicationEvidence;
import com.automarriage.evidence.EvidenceType;
import com.automarriage.persistence.ApplicationRecord;
import com.automarriage.persistence.ApplicationRepository;
import com.automarriage.storage.DocumentDownload;
import com.automarriage.storage.DocumentStorage;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SubmissionSnapshotService {
  private final ApplicationRepository applications;
  private final SubmissionSnapshotRepository snapshots;
  private final DocumentStorage storage;

  public SubmissionSnapshotService(
      ApplicationRepository applications, SubmissionSnapshotRepository snapshots, DocumentStorage storage) {
    this.applications = applications;
    this.snapshots = snapshots;
    this.storage = storage;
  }

  public SubmissionSnapshot capture(
      ApplicationRecord application,
      List<ApplicationEvidence> evidence,
      List<ApplicationDeclaration> declarations,
      UUID submittedBy,
      Instant submittedAt) {
    return snapshots.create(application, evidence, declarations, submittedBy, submittedAt);
  }

  public SubmissionSnapshotResponse getLatest(AuthenticatedPrincipal principal, UUID applicationId) {
    var application = ownedApplication(principal, applicationId);
    var snapshot = snapshots.findLatest(application.id())
        .orElseThrow(ApplicationNotSubmittedException::new);
    return response(application, snapshot);
  }

  public SubmissionSnapshotResponse getByNumber(
      AuthenticatedPrincipal principal, UUID applicationId, int submissionNumber) {
    var application = ownedApplication(principal, applicationId);
    var snapshot = requireSnapshot(application.id(), submissionNumber);
    return response(application, snapshot);
  }

  public DocumentDownload openDocument(
      AuthenticatedPrincipal principal,
      UUID applicationId,
      int submissionNumber,
      EvidenceType type,
      String disposition) {
    if (!"inline".equals(disposition) && !"attachment".equals(disposition)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Disposition must be inline or attachment");
    }
    var application = ownedApplication(principal, applicationId);
    var snapshot = requireSnapshot(application.id(), submissionNumber);
    var document = snapshot.documents().stream()
        .filter(item -> item.type() == type)
        .findFirst()
        .orElseThrow(SubmissionSnapshotService::notFound);
    return new DocumentDownload(document.originalFilename(), document.detectedMediaType(),
        document.sizeBytes(), storage.open(document.storageReference()));
  }

  private SubmissionSnapshot requireSnapshot(UUID applicationId, int submissionNumber) {
    var versions = snapshots.listVersions(applicationId);
    if (versions.isEmpty()) {
      throw new ApplicationNotSubmittedException();
    }
    return snapshots.findByNumber(applicationId, submissionNumber)
        .orElseThrow(SubmissionSnapshotService::notFound);
  }

  private ApplicationRecord ownedApplication(AuthenticatedPrincipal principal, UUID applicationId) {
    if (principal == null || !"CITIZEN".equals(principal.role())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Role not permitted");
    }
    if (applicationId == null) {
      throw notFound();
    }
    return applications.findById(applicationId)
        .filter(application -> application.ownerId().equals(principal.userId()))
        .orElseThrow(SubmissionSnapshotService::notFound);
  }

  private SubmissionSnapshotResponse response(ApplicationRecord application, SubmissionSnapshot snapshot) {
    var maskedDraft = IdentityMasker.mask(snapshot.draft());
    var documents = snapshot.documents().stream()
        .map(document -> new SubmissionDocumentSummary(document.type(), document.originalFilename(),
            document.detectedMediaType(), document.sizeBytes(), document.status(), document.registrarNote()))
        .toList();
    var versions = snapshots.listVersions(application.id());
    return new SubmissionSnapshotResponse(application.id(), application.applicationNumber(),
        application.status(), snapshot.submissionNumber(), snapshot.submittedAt(), maskedDraft,
        snapshot.acceptedDeclarations(), documents, versions);
  }

  private static ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found");
  }
}
