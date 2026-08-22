package com.automarriage.evidence;

import static org.assertj.core.api.Assertions.assertThat;

import com.automarriage.PostgresIntegrationTest;
import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcUserRepository;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class EvidenceConcurrencyTest extends PostgresIntegrationTest {
  @Autowired EvidenceRepository evidence;
  @Autowired JdbcApplicationRepository applications;
  @Autowired JdbcUserRepository users;
  @Autowired JdbcTemplate jdbc;

  private java.util.UUID applicationId;

  @BeforeEach
  void setUp() {
    jdbc.update("delete from certificates");
    jdbc.update("delete from application_history");
    jdbc.update("delete from marriage_applications");
    var owner = users.findOrCreateCitizen("9888888801");
    applicationId = applications.create(owner, TestDrafts.payload("Concurrent Bride"), Instant.now()).id();
    evidence.provide(applicationId, EvidenceType.BRIDE_IDENTITY, "bride.pdf", "initial-reference", 0,
        Instant.now());
  }

  @Test
  void exactlyOneConcurrentReplacementWinsExpectedVersion() throws Exception {
    var start = new CountDownLatch(1);
    try (var executor = Executors.newFixedThreadPool(2)) {
      var first = executor.submit(() -> replace(start, "first.pdf", "first-reference"));
      var second = executor.submit(() -> replace(start, "second.pdf", "second-reference"));
      start.countDown();

      var outcomes = java.util.Arrays.asList(
          first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
      assertThat(outcomes).filteredOn(value -> value == null).hasSize(1);
      assertThat(outcomes).filteredOn(StaleEvidenceVersionException.class::isInstance).hasSize(1);
    }

    assertThat(evidence.findAll(applicationId)).singleElement().satisfies(item -> {
      assertThat(item.version()).isEqualTo(2);
      assertThat(item.status()).isEqualTo(EvidenceStatus.PROVIDED);
      assertThat(item.reference()).isIn("first-reference", "second-reference");
    });
  }

  private RuntimeException replace(CountDownLatch start, String filename, String reference) {
    try {
      start.await(5, TimeUnit.SECONDS);
      evidence.provide(applicationId, EvidenceType.BRIDE_IDENTITY, filename, reference, 1, Instant.now());
      return null;
    } catch (RuntimeException exception) {
      return exception;
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      return new IllegalStateException(exception);
    }
  }
}
