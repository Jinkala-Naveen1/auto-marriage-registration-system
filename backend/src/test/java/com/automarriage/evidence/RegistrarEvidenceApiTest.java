package com.automarriage.evidence;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.automarriage.PostgresIntegrationTest;
import com.automarriage.auth.AuthProperties;
import com.automarriage.auth.AuthenticationService;
import com.automarriage.auth.ClientType;
import com.automarriage.auth.CredentialHasher;
import com.automarriage.auth.OtpChallengeService;
import com.automarriage.auth.RequestSourceKey;
import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcUserRepository;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class RegistrarEvidenceApiTest extends PostgresIntegrationTest {
  private static final Instant NOW = Instant.parse("2026-08-11T10:15:30Z");

  @Autowired MockMvc mockMvc;
  @Autowired JdbcApplicationRepository applications;
  @Autowired JdbcUserRepository users;
  @Autowired AuthenticationService authentication;
  @Autowired OtpChallengeService challenges;
  @Autowired AuthProperties properties;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearData() {
    jdbc.update("delete from application_history");
    jdbc.update("delete from marriage_applications");
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
  }

  @Test
  void registrarCanReviewSubmittedEvidence() throws Exception {
    var citizen = mobileLogin("9777777791");
    var registrar = mobileLogin("9000000000");
    var owner = users.findById(citizen.userId()).orElseThrow();
    var draft = applications.create(owner, TestDrafts.payload("Bride"), NOW);
    jdbc.update(
        "insert into application_documents (id, application_id, evidence_type, original_filename, "
            + "document_reference, status, registrar_note, version, created_at, updated_at) "
            + "values (?, ?, 'BRIDE_IDENTITY', 'bride-id.pdf', 'reference', 'PROVIDED', null, 1, ?, ?)",
        UUID.randomUUID(), draft.id(), Timestamp.from(NOW), Timestamp.from(NOW));
    var submitted = applications.transition(draft.id(), draft.version(), "DRAFT", "SUBMITTED",
        "Submitted by citizen", owner, NOW.plusSeconds(1));

    mockMvc.perform(post("/api/registrar/applications/{id}/evidence/BRIDE_IDENTITY/review", submitted.id())
            .header(HttpHeaders.AUTHORIZATION, registrar.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"status\":\"ACCEPTED\",\"note\":null,\"expectedVersion\":1}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("ACCEPTED"))
        .andExpect(jsonPath("$.version").value(2));
  }

  @Test
  void onlyRegistrarsCanReviewAndStaleReviewsDoNotOverwriteEvidence() throws Exception {
    var citizen = mobileLogin("9777777792");
    var registrar = mobileLogin("9000000000");
    var application = submittedApplicationWithBrideEvidence(citizen.userId());

    mockMvc.perform(post("/api/registrar/applications/{id}/evidence/BRIDE_IDENTITY/review", application.id())
            .header(HttpHeaders.AUTHORIZATION, citizen.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"status\":\"ACCEPTED\",\"expectedVersion\":1}"))
        .andExpect(status().isForbidden());
    mockMvc.perform(post("/api/registrar/applications/{id}/evidence/BRIDE_IDENTITY/review", application.id())
            .header(HttpHeaders.AUTHORIZATION, registrar.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"status\":\"ACCEPTED\",\"expectedVersion\":1}"))
        .andExpect(status().isOk());
    mockMvc.perform(post("/api/registrar/applications/{id}/evidence/BRIDE_IDENTITY/review", application.id())
            .header(HttpHeaders.AUTHORIZATION, registrar.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"status\":\"CORRECTION_REQUIRED\",\"note\":\"replace it\",\"expectedVersion\":1}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("STALE_EVIDENCE_VERSION"));
  }

  @Test
  void invalidReviewEvidenceTypeReturnsTheStableEvidenceError() throws Exception {
    var citizen = mobileLogin("9777777796");
    var registrar = mobileLogin("9000000000");
    var application = submittedApplicationWithBrideEvidence(citizen.userId());

    mockMvc.perform(post("/api/registrar/applications/{id}/evidence/NOT_A_TYPE/review", application.id())
            .header(HttpHeaders.AUTHORIZATION, registrar.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"status\":\"ACCEPTED\",\"expectedVersion\":1}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("EVIDENCE_TYPE_INVALID"));
  }

  @Test
  void correctionDecisionRequiresAReviewedCorrectionAndLeavesDeclarationsIntactOnFailure()
      throws Exception {
    var citizen = mobileLogin("9777777793");
    var registrar = mobileLogin("9000000000");
    var application = submittedApplicationWithBrideEvidence(citizen.userId());
    addDeclarations(application.id(), citizen.userId());

    mockMvc.perform(post("/api/registrar/applications/{id}/request-correction", application.id())
            .header(HttpHeaders.AUTHORIZATION, registrar.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"reason\":\"Please replace the document\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("EVIDENCE_REVIEW_INCOMPLETE"));

    assertThat(applications.findById(application.id()).orElseThrow().status()).isEqualTo("SUBMITTED");
    assertThat(jdbc.queryForObject("select count(*) from application_declarations where application_id = ?",
        Integer.class, application.id())).isEqualTo(2);
  }

  @Test
  void reviewedCorrectionInvalidatesDeclarationsAndRecordsTheTransitionAtomically() throws Exception {
    var citizen = mobileLogin("9777777794");
    var registrar = mobileLogin("9000000000");
    var application = submittedApplicationWithBrideEvidence(citizen.userId());
    addDeclarations(application.id(), citizen.userId());

    mockMvc.perform(post("/api/registrar/applications/{id}/evidence/BRIDE_IDENTITY/review", application.id())
            .header(HttpHeaders.AUTHORIZATION, registrar.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"status\":\"CORRECTION_REQUIRED\",\"note\":\"Please upload a legible copy\",\"expectedVersion\":1}"))
        .andExpect(status().isOk());
    mockMvc.perform(post("/api/registrar/applications/{id}/request-correction", application.id())
            .header(HttpHeaders.AUTHORIZATION, registrar.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"reason\":\"Please replace the document\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CORRECTION_REQUESTED"));

    assertThat(jdbc.queryForObject("select count(*) from application_declarations where application_id = ?",
        Integer.class, application.id())).isZero();
    assertThat(jdbc.queryForObject("select count(*) from application_history where application_id = ? and to_status = 'CORRECTION_REQUESTED'",
        Integer.class, application.id())).isEqualTo(1);
  }

  @Test
  void rejectionRemainsAvailableBeforeEvidenceReviewCompletes() throws Exception {
    var citizen = mobileLogin("9777777795");
    var registrar = mobileLogin("9000000000");
    var application = submittedApplicationWithBrideEvidence(citizen.userId());

    mockMvc.perform(post("/api/registrar/applications/{id}/reject", application.id())
            .header(HttpHeaders.AUTHORIZATION, registrar.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"reason\":\"Application cannot proceed\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("REJECTED"));
  }

  private com.automarriage.persistence.ApplicationRecord submittedApplicationWithBrideEvidence(UUID ownerId) {
    var owner = users.findById(ownerId).orElseThrow();
    var draft = applications.create(owner, TestDrafts.payload("Bride"), NOW);
    jdbc.update(
        "insert into application_documents (id, application_id, evidence_type, original_filename, "
            + "document_reference, status, registrar_note, version, created_at, updated_at) "
            + "values (?, ?, 'BRIDE_IDENTITY', 'bride-id.pdf', 'reference', 'PROVIDED', null, 1, ?, ?)",
        UUID.randomUUID(), draft.id(), Timestamp.from(NOW), Timestamp.from(NOW));
    return applications.transition(draft.id(), draft.version(), "DRAFT", "SUBMITTED",
        "Submitted by citizen", owner, NOW.plusSeconds(1));
  }

  private void addDeclarations(UUID applicationId, UUID citizenId) {
    for (var type : DeclarationType.required()) {
      jdbc.update("insert into application_declarations "
              + "(application_id, declaration_type, accepted_by, accepted_at, version) values (?, ?, ?, ?, 1)",
          applicationId, type.name(), citizenId, Timestamp.from(NOW));
    }
  }

  private MobileLogin mobileLogin(String mobile) {
    var challenge = challenges.issue(mobile, ClientType.MOBILE, source("mobile-" + mobile));
    var credentials = authentication.verify(challenge.challengeRef(), "123456");
    return new MobileLogin("Bearer " + credentials.sessionCredential(), credentials.principal().userId());
  }

  private RequestSourceKey source(String value) {
    return RequestSourceKey.fromTrustedInput(value, new CredentialHasher(), properties);
  }

  private record MobileLogin(String authorization, UUID userId) {}
}
