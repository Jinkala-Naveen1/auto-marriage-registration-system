package com.automarriage.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.ApplicationPayload;
import com.automarriage.draft.PartyDraft;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RepositoryContractTest {

  @Test
  void repositoryPortsSupportTypedPersistenceRecords() {
    var owner = new UserRecord(UUID.randomUUID(), "9876543210", "CITIZEN");
    var registrar = new UserRecord(UUID.randomUUID(), "9000000000", "REGISTRAR");
    var now = Instant.parse("2026-08-09T10:15:30Z");
    var payload = new ApplicationPayload(
        new ApplicationDraft(1, null, new PartyDraft("Anita", null, null, null, null),
            null, null, null, null), Map.of());
    var history = List.<Map<String, Object>>of(Map.of("to", "DRAFT"));
    var application = new ApplicationRecord(
        UUID.randomUUID(), "MAR-1001", owner.id(), "DRAFT", payload, 0L, now, now, history);
    var certificate = new CertificateRecord(
        UUID.randomUUID(), application.id(), "DRAFT-CERT-1002", "VERIFY123456", now, true);

    UserRepository users = new InMemoryUsers(owner, registrar);
    ApplicationRepository applications = new InMemoryApplications(application);
    CertificateRepository certificates = new InMemoryCertificates(certificate);

    assertThat(users.findOrCreateCitizen(owner.mobileNumber())).isEqualTo(owner);
    assertThat(users.findByMobileNumber(registrar.mobileNumber())).contains(registrar);
    assertThat(users.findByMobileNumber("9999999999")).isEmpty();
    assertThat(users.seedRegistrar(registrar.mobileNumber())).isEqualTo(registrar);
    assertThat(applications.create(owner, payload, now)).isEqualTo(application);
    assertThat(applications.findById(application.id())).contains(application);
    assertThat(applications.findById(UUID.randomUUID())).isEmpty();
    assertThat(applications.findByOwner(owner.id())).containsExactly(application);
    assertThat(applications.findRegistrarQueue()).isEmpty();
    assertThat(applications.updatePayload(application.id(), 0L, payload, now)).isEqualTo(application);
    assertThat(applications.transition(application.id(), 0L, "DRAFT", "SUBMITTED", "Submitted", owner, now))
        .isEqualTo(application);
    assertThat(certificates.createDraft(application.id())).isEqualTo(certificate);
    assertThat(certificates.findByApplicationId(application.id())).contains(certificate);
    assertThat(certificates.findByApplicationId(UUID.randomUUID())).isEmpty();
    assertThat(certificates.findByVerificationCode(certificate.verificationCode())).contains(certificate);
    assertThat(certificates.findByVerificationCode("UNKNOWN-CODE")).isEmpty();
  }

  private record InMemoryUsers(UserRecord citizen, UserRecord registrar) implements UserRepository {
    @Override
    public UserRecord findOrCreateCitizen(String mobileNumber) {
      return citizen;
    }

    @Override
    public Optional<UserRecord> findById(UUID id) {
      if (id.equals(citizen.id())) return Optional.of(citizen);
      if (id.equals(registrar.id())) return Optional.of(registrar);
      return Optional.empty();
    }

    @Override
    public Optional<UserRecord> findByMobileNumber(String mobileNumber) {
      if (mobileNumber.equals(citizen.mobileNumber())) return Optional.of(citizen);
      if (mobileNumber.equals(registrar.mobileNumber())) return Optional.of(registrar);
      return Optional.empty();
    }

    @Override
    public UserRecord seedRegistrar(String mobileNumber) {
      return registrar;
    }
  }

  private record InMemoryApplications(ApplicationRecord application) implements ApplicationRepository {
    @Override
    public ApplicationRecord create(UserRecord owner, ApplicationPayload payload, Instant createdAt) {
      if (!owner.id().equals(application.ownerId()) || !payload.equals(application.payload())) {
        throw new IllegalArgumentException("Unexpected application create contract");
      }
      return application;
    }

    @Override
    public Optional<ApplicationRecord> findById(UUID id) {
      return application.id().equals(id) ? Optional.of(application) : Optional.empty();
    }

    @Override
    public List<ApplicationRecord> findByOwner(UUID ownerId) {
      return application.ownerId().equals(ownerId) ? List.of(application) : List.of();
    }

    @Override
    public List<ApplicationRecord> findRegistrarQueue() {
      return List.of();
    }

    @Override
    public ApplicationRecord updatePayload(
        UUID id, long expectedVersion, ApplicationPayload payload, Instant updatedAt) {
      if (!application.id().equals(id) || application.version() != expectedVersion) {
        throw new StaleApplicationVersionException();
      }
      return application;
    }

    @Override
    public ApplicationRecord transition(
        UUID id,
        long expectedVersion,
        String from,
        String to,
        String comment,
        UserRecord actor,
        Instant occurredAt) {
      if (!application.id().equals(id) || application.version() != expectedVersion
          || !application.status().equals(from)) {
        throw new StaleApplicationVersionException();
      }
      return application;
    }
  }

  private record InMemoryCertificates(CertificateRecord certificate) implements CertificateRepository {
    @Override
    public CertificateRecord createDraft(UUID applicationId) {
      return certificate;
    }

    @Override
    public Optional<CertificateRecord> findByApplicationId(UUID applicationId) {
      return certificate.applicationId().equals(applicationId) ? Optional.of(certificate) : Optional.empty();
    }

    @Override
    public Optional<CertificateRecord> findByVerificationCode(String verificationCode) {
      return certificate.verificationCode().equals(verificationCode)
          ? Optional.of(certificate)
          : Optional.empty();
    }
  }
}
