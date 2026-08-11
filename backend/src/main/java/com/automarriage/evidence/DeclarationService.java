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
public class DeclarationService {
  private final ApplicationRepository applications;
  private final DeclarationRepository declarations;
  private final Clock clock;

  public DeclarationService(
      ApplicationRepository applications, DeclarationRepository declarations, Clock clock) {
    this.applications = applications;
    this.declarations = declarations;
    this.clock = clock;
  }

  public List<DeclarationResponse> acceptAll(
      AuthenticatedPrincipal principal, UUID applicationId, AcceptDeclarationsRequest request) {
    var application = ownedApplication(principal, applicationId);
    if (request == null || !DeclarationType.required().equals(request.acceptedDeclarations())) {
      throw declarationRequired();
    }
    return declarations.acceptAll(application.id(), principal.userId(), request.acceptedDeclarations(),
        Instant.now(clock)).stream().map(DeclarationService::response).toList();
  }

  public void invalidateAll(UUID applicationId) {
    declarations.invalidateAll(applicationId);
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
        .orElseThrow(DeclarationService::notFound);
  }

  private static DeclarationResponse response(ApplicationDeclaration declaration) {
    return new DeclarationResponse(
        declaration.type(), declaration.acceptedBy(), declaration.acceptedAt(), declaration.version());
  }

  private static EvidenceException declarationRequired() {
    return new EvidenceException("DECLARATION_REQUIRED", "All declarations must be accepted");
  }

  private static ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found");
  }
}
