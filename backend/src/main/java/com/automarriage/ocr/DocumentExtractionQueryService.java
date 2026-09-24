package com.automarriage.ocr;

import com.automarriage.auth.AuthenticatedPrincipal;
import com.automarriage.evidence.EvidenceRepository;
import com.automarriage.evidence.EvidenceType;
import com.automarriage.persistence.ApplicationRecord;
import com.automarriage.persistence.ApplicationRepository;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DocumentExtractionQueryService {
  private final ApplicationRepository applications;
  private final EvidenceRepository evidence;
  private final DocumentExtractionRepository extractions;

  public DocumentExtractionQueryService(
      ApplicationRepository applications, EvidenceRepository evidence, DocumentExtractionRepository extractions) {
    this.applications = applications;
    this.evidence = evidence;
    this.extractions = extractions;
  }

  public DocumentExtractionResponse getExtraction(
      AuthenticatedPrincipal principal, UUID applicationId, EvidenceType type) {
    var application = ownedApplication(principal, applicationId);
    var document = evidence.find(application.id(), type).orElseThrow(DocumentExtractionQueryService::notFound);
    if (!"OCR_COMPLETE".equals(document.processingStatus())) {
      return new DocumentExtractionResponse(document.processingStatus(), null);
    }
    var stored = extractions.find(application.id(), type).orElseThrow(DocumentExtractionQueryService::notFound);
    return new DocumentExtractionResponse(document.processingStatus(), stored.fields());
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
        .orElseThrow(DocumentExtractionQueryService::notFound);
  }

  private static ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found");
  }
}
