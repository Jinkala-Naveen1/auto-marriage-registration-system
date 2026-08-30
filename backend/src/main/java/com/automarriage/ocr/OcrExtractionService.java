package com.automarriage.ocr;

import com.automarriage.auth.AuthenticatedPrincipal;
import com.automarriage.api.ApplicationResponse;
import com.automarriage.api.ApplicationResponses;
import com.automarriage.draft.ApplicationPayload;
import com.automarriage.draft.DraftValidationException;
import com.automarriage.draft.DraftValidationService;
import com.automarriage.persistence.ApplicationRecord;
import com.automarriage.persistence.ApplicationRepository;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OcrExtractionService {
  private final ApplicationRepository applications;
  private final OcrExtractionRepository extractions;
  private final LocalDocumentStore documents;
  private final DocumentOcrPipeline pipeline;
  private final Clock clock;
  private final OcrDraftMapper draftMapper;
  private final DraftValidationService validation;

  @Autowired
  public OcrExtractionService(ApplicationRepository applications, OcrExtractionRepository extractions,
      LocalDocumentStore documents, DocumentOcrPipeline pipeline, OcrDraftMapper draftMapper,
      DraftValidationService validation) {
    this(applications, extractions, documents, pipeline, Clock.systemUTC(), draftMapper, validation);
  }

  OcrExtractionService(ApplicationRepository applications, OcrExtractionRepository extractions,
      LocalDocumentStore documents, DocumentOcrPipeline pipeline, Clock clock) {
    this(applications, extractions, documents, pipeline, clock, new OcrDraftMapper(), new DraftValidationService());
  }

  OcrExtractionService(ApplicationRepository applications, OcrExtractionRepository extractions,
      LocalDocumentStore documents, DocumentOcrPipeline pipeline, Clock clock, OcrDraftMapper draftMapper,
      DraftValidationService validation) {
    this.applications = applications; this.extractions = extractions; this.documents = documents;
    this.pipeline = pipeline; this.clock = clock; this.draftMapper = draftMapper; this.validation = validation;
  }

  public OcrExtractionResponse extract(AuthenticatedPrincipal principal, UUID applicationId,
      OcrDocumentKind kind, UUID witnessId, MultipartFile file) {
    ApplicationRecord application = requireOwnedDraft(principal, applicationId);
    validateAssociation(kind, witnessId, application);
    try {
      StoredDocument stored = documents.store(applicationId, file.getOriginalFilename(),
          file.getInputStream(), file.getSize());
      OcrPipelineResult result = pipeline.extract(kind, stored);
      OcrExtraction extraction = new OcrExtraction(UUID.randomUUID(), applicationId, principal.userId(),
          kind, witnessId, stored.originalFilename(), stored.reference(), result.rawText(),
          result.parsed().fields(), OcrExtractionStatus.COMPLETED, result.engineVersion(),
          result.parserVersion(), Instant.now(clock), null, null, null, null);
      return OcrExtractionResponse.from(extractions.save(extraction));
    } catch (IOException failure) {
      throw new OcrException("OCR_UPLOAD_INVALID", "Uploaded document could not be read", failure);
    }
  }

  public OcrExtractionResponse get(AuthenticatedPrincipal principal, UUID applicationId, UUID extractionId) {
    requireCitizen(principal);
    return extractions.findOwned(applicationId, principal.userId(), extractionId)
        .map(OcrExtractionResponse::from).orElseThrow(OcrExtractionService::notFound);
  }

  @Transactional
  public ApplicationResponse confirm(AuthenticatedPrincipal principal, UUID applicationId, UUID extractionId,
      long expectedVersion, ConfirmOcrExtractionRequest request) {
    ApplicationRecord current = requireOwnedDraft(principal, applicationId);
    OcrExtraction extraction = extractions.findOwned(applicationId, principal.userId(), extractionId)
        .orElseThrow(OcrExtractionService::notFound);
    if (extraction.status() == OcrExtractionStatus.CONFIRMED) {
      return ApplicationResponses.from(current);
    }
    if (current.version() != expectedVersion) throw new com.automarriage.persistence.StaleApplicationVersionException();
    request.fields().keySet().forEach(key -> {
      if (!extraction.fields().containsKey(key))
        throw new OcrException("OCR_REVIEW_INVALID", "Reviewed field was not extracted: " + key);
    });
    var draft = draftMapper.apply(current.payload().draft(), extraction.documentKind(),
        extraction.witnessId(), request.fields());
    var violations = validation.validate(draft);
    if (!violations.isEmpty()) throw new DraftValidationException(violations);
    ApplicationRecord updated = applications.updatePayload(applicationId, expectedVersion,
        new ApplicationPayload(draft, current.payload().retainedLegacy()), Instant.now(clock));
    if (!extractions.markConfirmed(extractionId, applicationId, expectedVersion, updated.version(),
        request.fields(), Instant.now(clock))) {
      throw new OcrException("OCR_CONFIRMATION_CONFLICT", "OCR extraction was already confirmed");
    }
    return ApplicationResponses.from(updated);
  }

  private ApplicationRecord requireOwnedDraft(AuthenticatedPrincipal principal, UUID applicationId) {
    requireCitizen(principal);
    ApplicationRecord application = applications.findById(applicationId).orElseThrow(OcrExtractionService::notFound);
    if (!application.ownerId().equals(principal.userId())) throw notFound();
    if (!Set.of("DRAFT", "CORRECTION_REQUESTED").contains(application.status())) {
      throw new OcrException("OCR_APPLICATION_STATE_INVALID", "Application cannot accept OCR documents");
    }
    return application;
  }

  private static void validateAssociation(OcrDocumentKind kind, UUID witnessId, ApplicationRecord application) {
    if (kind == OcrDocumentKind.WITNESS_IDENTITY) {
      boolean found = witnessId != null && application.payload().draft().witnesses().stream()
          .anyMatch(witness -> witnessId.equals(witness.id()));
      if (!found) throw new OcrException("OCR_WITNESS_INVALID", "Witness document requires a valid witness ID");
    } else if (witnessId != null) {
      throw new OcrException("OCR_WITNESS_INVALID", "Witness ID is valid only for witness documents");
    }
  }

  private static void requireCitizen(AuthenticatedPrincipal principal) {
    if (!"CITIZEN".equals(principal.role())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Citizen role required");
    }
  }

  private static ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "OCR extraction not found");
  }
}
