package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.draft.ApplicationPayload;
import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.MarriageDetailsDraft;
import com.automarriage.draft.PartyDraft;
import com.automarriage.draft.WitnessDraft;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.automarriage.persistence.ApplicationRecord;
import com.automarriage.persistence.ApplicationRepository;
import com.automarriage.persistence.CertificateRecord;
import com.automarriage.persistence.CertificateRepository;
import com.automarriage.persistence.StaleApplicationVersionException;
import com.automarriage.persistence.UserRecord;
import com.automarriage.persistence.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class StoreOptimisticUpdateTest {

  @Test
  void futureVersionCannotConsumeAConcurrentSubmission() throws Exception {
    var ownerId = UUID.randomUUID();
    var applicationId = UUID.randomUUID();
    var createdAt = Instant.parse("2026-08-09T10:15:30Z");
    var initial = new ApplicationRecord(
        applicationId,
        "MAR-1001",
        ownerId,
        "DRAFT",
        completePayload(),
        0L,
        createdAt,
        createdAt,
        List.of());
    var applications = new RacingApplicationRepository(initial);
    var store = new Store(
        new SeedOnlyUserRepository(), applications, new UnusedCertificateRepository());
    var citizen = new Store.User(ownerId.toString(), "9876543210", "CITIZEN");
    var executor = Executors.newSingleThreadExecutor();

    applications.pauseNextReadAfterSnapshot();
    try {
      var futureUpdate = executor.submit(() -> store.update(
          citizen,
          applicationId.toString(),
          1L,
          new ApplicationDraft(1, null,
              new PartyDraft("Future overwrite", LocalDate.of(2000, 1, 1), null, null, null),
              completePayload().draft().groom(), completePayload().draft().marriage(),
              completePayload().draft().witnesses(), null)));
      applications.awaitPausedRead();

      var winningSubmission = applications.transition(
          applicationId, 0L, "DRAFT", "SUBMITTED", "Submitted by citizen",
          new UserRecord(ownerId, "9876543210", "CITIZEN"), Instant.now());
      assertThat(winningSubmission.status()).isEqualTo("SUBMITTED");
      assertThat(winningSubmission.payload().draft().bride().legalName()).isEqualTo("Winning Bride");
      assertThat(winningSubmission.version()).isEqualTo(1L);

      applications.resumePausedRead();

      assertThatThrownBy(() -> futureUpdate.get(5, TimeUnit.SECONDS))
          .isInstanceOf(ExecutionException.class)
          .satisfies(error -> assertThat(error.getCause())
              .isInstanceOfSatisfying(ResponseStatusException.class, cause -> {
                assertThat(cause.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
              }));

      var reloaded = store.get(citizen, applicationId.toString());
      assertThat(reloaded.status()).isEqualTo("SUBMITTED");
      assertThat(reloaded.draft().bride().legalName()).isEqualTo("Winning Bride");
      assertThat(reloaded.version()).isEqualTo(1L);
    } finally {
      applications.resumePausedRead();
      executor.shutdownNow();
    }
  }

  private static final class SeedOnlyUserRepository implements UserRepository {
    @Override
    public UserRecord findOrCreateCitizen(String mobileNumber) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Optional<UserRecord> findById(UUID id) {
      return Optional.empty();
    }

    @Override
    public Optional<UserRecord> findByMobileNumber(String mobileNumber) {
      return Optional.empty();
    }

    @Override
    public UserRecord seedRegistrar(String mobileNumber) {
      return new UserRecord(UUID.randomUUID(), mobileNumber, "REGISTRAR");
    }
  }

  private static final class UnusedCertificateRepository implements CertificateRepository {
    @Override
    public CertificateRecord createDraft(UUID applicationId) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Optional<CertificateRecord> findByApplicationId(UUID applicationId) {
      return Optional.empty();
    }

    @Override
    public Optional<CertificateRecord> findByVerificationCode(String verificationCode) {
      return Optional.empty();
    }
  }

  private static ApplicationPayload completePayload() {
    var draft = new ApplicationDraft(
        1,
        null,
        new PartyDraft("Winning Bride", LocalDate.of(2000, 1, 1), null, null, null),
        new PartyDraft("Winning Groom", LocalDate.of(1999, 1, 1), null, null, null),
        new MarriageDetailsDraft(LocalDate.of(2026, 8, 9), "1 Example Road", "Bengaluru", null, null),
        List.of(
            new WitnessDraft(null, "One", null, null, null),
            new WitnessDraft(null, "Two", null, null, null)),
        null);
    var documents = new ObjectMapper().valueToTree(
        List.of("BRIDE_ID", "GROOM_ID", "WITNESS_ID", "MARRIAGE_PHOTO"));
    return new ApplicationPayload(draft, Map.of("documentTypes", documents));
  }

  private static final class RacingApplicationRepository implements ApplicationRepository {
    private final CountDownLatch pausedRead = new CountDownLatch(1);
    private final CountDownLatch resumeRead = new CountDownLatch(1);
    private ApplicationRecord current;
    private boolean pauseNextRead;

    private RacingApplicationRepository(ApplicationRecord initial) {
      current = initial;
    }

    void pauseNextReadAfterSnapshot() {
      synchronized (this) {
        pauseNextRead = true;
      }
    }

    void awaitPausedRead() throws InterruptedException {
      assertThat(pausedRead.await(5, TimeUnit.SECONDS))
          .as("future update captured its version-0 snapshot")
          .isTrue();
    }

    void resumePausedRead() {
      resumeRead.countDown();
    }

    @Override
    public ApplicationRecord create(
        UserRecord owner, ApplicationPayload payload, Instant createdAt) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Optional<ApplicationRecord> findById(UUID id) {
      ApplicationRecord snapshot;
      boolean pause;
      synchronized (this) {
        if (!current.id().equals(id)) return Optional.empty();
        snapshot = current;
        pause = pauseNextRead;
        pauseNextRead = false;
      }
      if (pause) {
        pausedRead.countDown();
        awaitResume();
      }
      return Optional.of(snapshot);
    }

    @Override
    public synchronized List<ApplicationRecord> findByOwner(UUID ownerId) {
      return current.ownerId().equals(ownerId) ? List.of(current) : List.of();
    }

    @Override
    public synchronized List<ApplicationRecord> findRegistrarQueue() {
      return "DRAFT".equals(current.status()) ? List.of() : List.of(current);
    }

    @Override
    public synchronized ApplicationRecord updatePayload(
        UUID id, long expectedVersion, ApplicationPayload payload, Instant updatedAt) {
      requireCurrent(id, expectedVersion);
      current = new ApplicationRecord(
          current.id(),
          current.applicationNumber(),
          current.ownerId(),
          current.status(),
          payload,
          current.version() + 1,
          current.createdAt(),
          updatedAt,
          current.history());
      return current;
    }

    @Override
    public synchronized ApplicationRecord transition(
        UUID id,
        long expectedVersion,
        String from,
        String to,
        String comment,
        UserRecord actor,
        Instant occurredAt) {
      requireCurrent(id, expectedVersion);
      var history = new ArrayList<>(current.history());
      history.add(Map.of(
          "from", from,
          "to", to,
          "comment", comment,
          "actorRole", actor.role(),
          "at", occurredAt.toString()));
      current = new ApplicationRecord(
          current.id(),
          current.applicationNumber(),
          current.ownerId(),
          to,
          current.payload(),
          current.version() + 1,
          current.createdAt(),
          occurredAt,
          history);
      return current;
    }

    private void requireCurrent(UUID id, long expectedVersion) {
      if (!current.id().equals(id) || current.version() != expectedVersion) {
        throw new StaleApplicationVersionException();
      }
    }

    private void awaitResume() {
      try {
        if (!resumeRead.await(5, TimeUnit.SECONDS)) {
          throw new AssertionError("timed out waiting to resume the captured snapshot");
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new AssertionError("interrupted while waiting to resume the captured snapshot", e);
      }
    }
  }
}
