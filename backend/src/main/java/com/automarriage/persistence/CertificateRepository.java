package com.automarriage.persistence;

import java.util.Optional;
import java.util.UUID;

public interface CertificateRepository {
  CertificateRecord createDraft(UUID applicationId);

  Optional<CertificateRecord> findByApplicationId(UUID applicationId);

  Optional<CertificateRecord> findByVerificationCode(String verificationCode);
}
