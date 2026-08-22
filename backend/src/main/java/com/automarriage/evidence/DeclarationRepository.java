package com.automarriage.evidence;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface DeclarationRepository {
  List<ApplicationDeclaration> findAll(UUID applicationId);

  List<ApplicationDeclaration> acceptAll(UUID applicationId, UUID citizenId,
      Set<DeclarationType> types, Instant now);

  int invalidateAll(UUID applicationId);
}
