package com.automarriage.storage;

import com.automarriage.auth.AuthenticatedPrincipal;
import com.automarriage.evidence.ApplicationEvidence;
import com.automarriage.evidence.EvidenceRepository;
import com.automarriage.evidence.EvidenceType;
import com.automarriage.evidence.SecureEvidenceReferenceGenerator;
import com.automarriage.ocr.DocumentExtractionOrchestrator;
import com.automarriage.persistence.ApplicationRecord;
import com.automarriage.persistence.ApplicationRepository;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DocumentService {
  private static final Set<EvidenceType> OCR_ELIGIBLE_TYPES = Set.of(
      EvidenceType.BRIDE_IDENTITY, EvidenceType.GROOM_IDENTITY, EvidenceType.MARRIAGE_EVIDENCE);

  private final ApplicationRepository applications;
  private final EvidenceRepository evidence;
  private final DocumentStorage storage;
  private final UploadPolicy policy;
  private final SecureEvidenceReferenceGenerator publicReferences;
  private final DocumentExtractionOrchestrator extraction;
  private final boolean ocrEnabled;
  private final Clock clock;

  public DocumentService(ApplicationRepository applications, EvidenceRepository evidence,
      DocumentStorage storage, UploadPolicy policy, SecureEvidenceReferenceGenerator publicReferences,
      DocumentExtractionOrchestrator extraction,
      @Value("${app.ocr.enabled:true}") boolean ocrEnabled,
      Clock clock) {
    this.applications = applications;
    this.evidence = evidence;
    this.storage = storage;
    this.policy = policy;
    this.publicReferences = publicReferences;
    this.extraction = extraction;
    this.ocrEnabled = ocrEnabled;
    this.clock = clock;
  }

  public DocumentResponse upload(AuthenticatedPrincipal principal, UUID applicationId,
      EvidenceType type, MultipartFile file, long expectedVersion) {
    ApplicationRecord application = ownedCitizenApplication(principal, applicationId);
    if (file == null || expectedVersion < 0) throw new DocumentPolicyException("DOCUMENT_REQUEST_INVALID");
    byte[] bytes;
    try {
      bytes = file.getBytes();
    } catch (IOException exception) {
      throw new DocumentPolicyException("DOCUMENT_READ_FAILED");
    }
    UploadPolicy.ValidatedUpload valid = policy.validate(
        file.getOriginalFilename(), file.getContentType(), bytes);
    ApplicationEvidence previous = evidence.find(applicationId, type).orElse(null);
    StoredDocument stored = storage.put(applicationId, type, new ByteArrayInputStream(bytes), bytes.length);
    ApplicationEvidence updated;
    try {
      updated = evidence.store(application.id(), type, valid.filename(), publicReferences.generate(),
          stored.storageReference(), stored.sha256(), valid.detectedMediaType(), stored.sizeBytes(),
          expectedVersion, Instant.now(clock));
    } catch (RuntimeException exception) {
      tryDelete(stored.storageReference());
      throw exception;
    }
    if (previous != null && previous.storageReference() != null
        && !previous.storageReference().equals(stored.storageReference())) {
      tryDelete(previous.storageReference());
    }
    if (ocrEnabled && OCR_ELIGIBLE_TYPES.contains(type) && valid.detectedMediaType() != null
        && valid.detectedMediaType().startsWith("image/")) {
      updated = evidence.updateProcessingStatus(application.id(), type, "OCR_PENDING", null);
      extraction.runExtraction(application.id(), type, stored.storageReference(), valid.detectedMediaType());
    }
    return response(updated);
  }

  public DocumentDownload download(AuthenticatedPrincipal principal, UUID applicationId,
      EvidenceType type) {
    ApplicationRecord application = applications.findById(applicationId)
        .orElseThrow(DocumentService::notFound);
    boolean owner = "CITIZEN".equals(principal.role())
        && application.ownerId().equals(principal.userId());
    if (!owner && !"REGISTRAR".equals(principal.role())) throw notFound();
    ApplicationEvidence document = evidence.find(applicationId, type)
        .filter(item -> item.storageReference() != null).orElseThrow(DocumentService::notFound);
    return new DocumentDownload(document.originalFilename(), document.detectedMediaType(),
        document.sizeBytes(), storage.open(document.storageReference()));
  }

  public void delete(AuthenticatedPrincipal principal, UUID applicationId, EvidenceType type,
      long expectedVersion) {
    ownedCitizenApplication(principal, applicationId);
    ApplicationEvidence deleted = evidence.delete(applicationId, type, expectedVersion);
    if (deleted.storageReference() != null) storage.delete(deleted.storageReference());
  }

  private ApplicationRecord ownedCitizenApplication(AuthenticatedPrincipal principal, UUID id) {
    if (principal == null || !"CITIZEN".equals(principal.role())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Role not permitted");
    }
    return applications.findById(id).filter(item -> item.ownerId().equals(principal.userId()))
        .orElseThrow(DocumentService::notFound);
  }

  private void tryDelete(String reference) {
    try {
      storage.delete(reference);
    } catch (DocumentStorageException ignored) {
      // A later local maintenance pass can remove an orphan; never roll back the authoritative new row.
    }
  }

  private static DocumentResponse response(ApplicationEvidence value) {
    return new DocumentResponse(value.type(), value.originalFilename(), value.detectedMediaType(),
        value.sizeBytes(), value.status(), value.processingStatus(), value.version());
  }

  private static ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found");
  }
}
