package com.automarriage.ocr;

import static org.assertj.core.api.Assertions.assertThat;

import com.automarriage.PostgresIntegrationTest;
import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.ApplicationPayload;
import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcOcrExtractionRepository;
import com.automarriage.persistence.JdbcUserRepository;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class JdbcOcrExtractionRepositoryTest extends PostgresIntegrationTest {
  private static final Instant NOW = Instant.parse("2026-08-30T00:00:00Z");
  @Autowired JdbcOcrExtractionRepository repository;
  @Autowired JdbcApplicationRepository applications;
  @Autowired JdbcUserRepository users;
  @Autowired JdbcTemplate jdbc;
  private UUID applicationId;
  private UUID ownerId;

  @BeforeEach void setUp() {
    jdbc.update("delete from marriage_applications");
    var owner = users.findOrCreateCitizen("9876543261");
    ownerId = owner.id();
    applicationId = applications.create(owner,
        new ApplicationPayload(ApplicationDraft.empty(), Map.of()), NOW).id();
  }

  @Test void persistsReloadsAndConfirmsExtractionOnlyOnce() {
    OcrExtraction extraction = new OcrExtraction(UUID.randomUUID(), applicationId, ownerId,
        OcrDocumentKind.BRIDE_IDENTITY, null, "bride.png", "opaque-reference-1234567890abcdef",
        "Name: ABC", Map.of("name", ExtractedField.recognized("ABC", "ABC", 96)),
        OcrExtractionStatus.COMPLETED, "tesseract-eng", "v1", NOW,
        null, null, null, null);

    repository.save(extraction);
    OcrExtraction loaded = repository.findOwned(applicationId, ownerId, extraction.id()).orElseThrow();
    assertThat(loaded.documentReference()).isEqualTo("opaque-reference-1234567890abcdef");
    assertThat(loaded.fields().get("name").value()).isEqualTo("ABC");

    assertThat(repository.markConfirmed(extraction.id(), applicationId, 1, 2,
        Map.of("name", "ABC"), NOW.plusSeconds(1))).isTrue();
    assertThat(repository.markConfirmed(extraction.id(), applicationId, 1, 2,
        Map.of("name", "ABC"), NOW.plusSeconds(2))).isFalse();
    assertThat(repository.findOwned(applicationId, ownerId, extraction.id()).orElseThrow().status())
        .isEqualTo(OcrExtractionStatus.CONFIRMED);
  }
}
