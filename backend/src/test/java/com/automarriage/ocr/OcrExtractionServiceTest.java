package com.automarriage.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.PostgresIntegrationTest;
import com.automarriage.auth.AuthenticatedPrincipal;
import com.automarriage.auth.ClientType;
import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.ApplicationPayload;
import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcUserRepository;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(classes = OcrExtractionServiceTest.FakeOcrConfiguration.class)
class OcrExtractionServiceTest extends PostgresIntegrationTest {
  @Autowired OcrExtractionService service;
  @Autowired JdbcApplicationRepository applications;
  @Autowired JdbcUserRepository users;
  @Autowired JdbcTemplate jdbc;
  private UUID applicationId;
  private AuthenticatedPrincipal owner;

  @BeforeEach void setUp() {
    jdbc.update("delete from marriage_applications");
    var user = users.findOrCreateCitizen("9876543262");
    owner = new AuthenticatedPrincipal(user.id(), user.mobileNumber(), user.role(), UUID.randomUUID(), ClientType.MOBILE);
    applicationId = applications.create(user,
        new ApplicationPayload(ApplicationDraft.empty(), Map.of()), Instant.now()).id();
  }

  @Test void storesParsesAndPersistsOwnedExtractionWithoutUpdatingDraft() {
    var file = new MockMultipartFile("file", "bride.png", "image/png", "fixture".getBytes());

    OcrExtractionResponse response = service.extract(owner, applicationId,
        OcrDocumentKind.BRIDE_IDENTITY, null, file);

    assertThat(response.fields().get("name").value()).isEqualTo("ABC");
    assertThat(response.documentReference()).matches("[A-Za-z0-9_-]{32}");
    assertThat(service.get(owner, applicationId, response.id()).rawText()).isEqualTo("Name: ABC");
    assertThat(applications.findById(applicationId).orElseThrow().version()).isZero();
  }

  @Test void hidesAnotherCitizensApplicationAndRequiresWitnessAssociation() {
    var other = users.findOrCreateCitizen("9876543263");
    var principal = new AuthenticatedPrincipal(other.id(), other.mobileNumber(), other.role(),
        UUID.randomUUID(), ClientType.MOBILE);
    var file = new MockMultipartFile("file", "id.png", "image/png", "fixture".getBytes());

    assertThatThrownBy(() -> service.extract(principal, applicationId,
        OcrDocumentKind.BRIDE_IDENTITY, null, file)).isInstanceOfSatisfying(ResponseStatusException.class,
            error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    assertThatThrownBy(() -> service.extract(owner, applicationId,
        OcrDocumentKind.WITNESS_IDENTITY, null, file)).isInstanceOfSatisfying(OcrException.class,
            error -> assertThat(error.code()).isEqualTo("OCR_WITNESS_INVALID"));
  }

  @Test void confirmsReviewedValuesOnceAndRejectsAStaleFirstConfirmation() {
    var file = new MockMultipartFile("file", "bride.png", "image/png", "fixture".getBytes());
    OcrExtractionResponse extraction = service.extract(owner, applicationId,
        OcrDocumentKind.BRIDE_IDENTITY, null, file);

    var first = service.confirm(owner, applicationId, extraction.id(), 0,
        new ConfirmOcrExtractionRequest(Map.of("name", "ABC")));
    var duplicate = service.confirm(owner, applicationId, extraction.id(), 0,
        new ConfirmOcrExtractionRequest(Map.of("name", "ABC")));

    assertThat(first.version()).isEqualTo(1);
    assertThat(first.draft().bride().legalName()).isEqualTo("ABC");
    assertThat(duplicate.version()).isEqualTo(1);

    OcrExtractionResponse second = service.extract(owner, applicationId,
        OcrDocumentKind.BRIDE_IDENTITY, null, file);
    assertThatThrownBy(() -> service.confirm(owner, applicationId, second.id(), 0,
        new ConfirmOcrExtractionRequest(Map.of("name", "ABC"))))
        .isInstanceOf(com.automarriage.persistence.StaleApplicationVersionException.class);
  }

  @TestConfiguration
  static class FakeOcrConfiguration {
    @Bean @Primary DocumentOcrPipeline fakePipeline() {
      return (kind, document) -> new OcrPipelineResult("Name: ABC", 98,
          new ParsedDocument(Map.of("name", ExtractedField.recognized("ABC", "ABC", 98))),
          "fake-eng", "v1");
    }
  }
}
