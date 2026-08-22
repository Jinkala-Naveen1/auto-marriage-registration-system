package com.automarriage.evidence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import jakarta.servlet.http.Cookie;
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
class EvidenceApiTest extends PostgresIntegrationTest {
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
  void citizenCanProvideMetadataButCannotSupplyAReferenceOrFileContent() throws Exception {
    var citizen = mobileLogin("9777777711");
    var applicationId = applicationFor(citizen.userId());

    mockMvc.perform(put("/api/applications/{id}/evidence/BRIDE_IDENTITY", applicationId)
            .header(HttpHeaders.AUTHORIZATION, citizen.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"originalFilename\":\"bride-id.pdf\",\"expectedVersion\":0}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reference").value(org.hamcrest.Matchers.matchesPattern("[A-Za-z0-9_-]{43}")))
        .andExpect(jsonPath("$.status").value("PROVIDED"));

    mockMvc.perform(put("/api/applications/{id}/evidence/GROOM_IDENTITY", applicationId)
            .header(HttpHeaders.AUTHORIZATION, citizen.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"originalFilename\":\"id.pdf\",\"expectedVersion\":0,"
                + "\"url\":\"https://x\",\"fileContent\":\"SGVsbG8=\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
  }

  @Test
  void anotherCitizenGetsTheSameNotFoundResponseAsForAnUnknownApplication() throws Exception {
    var owner = mobileLogin("9777777712");
    var other = mobileLogin("9777777713");
    var applicationId = applicationFor(owner.userId());

    String hidden = mockMvc.perform(get("/api/applications/{id}/evidence", applicationId)
            .header(HttpHeaders.AUTHORIZATION, other.authorization()))
        .andExpect(status().isNotFound())
        .andReturn().getResponse().getContentAsString();
    String missing = mockMvc.perform(get("/api/applications/{id}/evidence", UUID.randomUUID())
            .header(HttpHeaders.AUTHORIZATION, other.authorization()))
        .andExpect(status().isNotFound())
        .andReturn().getResponse().getContentAsString();

    assertThat(hidden).isEqualTo(missing);
  }

  @Test
  void registrarCannotMutateEvidenceAndInvalidTypeOrFilenameIsRejected() throws Exception {
    var citizen = mobileLogin("9777777714");
    var registrar = mobileLogin("9000000000");
    var applicationId = applicationFor(citizen.userId());

    mockMvc.perform(put("/api/applications/{id}/evidence/BRIDE_IDENTITY", applicationId)
            .header(HttpHeaders.AUTHORIZATION, registrar.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"originalFilename\":\"bride-id.pdf\",\"expectedVersion\":0}"))
        .andExpect(status().isForbidden());
    mockMvc.perform(put("/api/applications/{id}/evidence/NOT_A_TYPE", applicationId)
            .header(HttpHeaders.AUTHORIZATION, citizen.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"originalFilename\":\"bride-id.pdf\",\"expectedVersion\":0}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("EVIDENCE_TYPE_INVALID"));
    mockMvc.perform(put("/api/applications/{id}/evidence/BRIDE_IDENTITY", applicationId)
            .header(HttpHeaders.AUTHORIZATION, citizen.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"originalFilename\":\"../bride-id.pdf\",\"expectedVersion\":0}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("EVIDENCE_METADATA_INVALID"));
  }

  @Test
  void cookieCsrfAndBearerCredentialsCanBothProvideEvidence() throws Exception {
    var cookieCitizen = webLogin("9777777715");
    var bearerCitizen = mobileLogin("9777777716");
    var cookieApplication = applicationFor(cookieCitizen.userId());
    var bearerApplication = applicationFor(bearerCitizen.userId());

    mockMvc.perform(put("/api/applications/{id}/evidence/BRIDE_IDENTITY", cookieApplication)
            .cookie(cookieCitizen.sessionCookie(), cookieCitizen.csrfCookie())
            .header("X-CSRF-Token", cookieCitizen.csrfCookie().getValue())
            .contentType(APPLICATION_JSON)
            .content("{\"originalFilename\":\"cookie.pdf\",\"expectedVersion\":0}"))
        .andExpect(status().isOk());
    mockMvc.perform(put("/api/applications/{id}/evidence/BRIDE_IDENTITY", bearerApplication)
            .header(HttpHeaders.AUTHORIZATION, bearerCitizen.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"originalFilename\":\"bearer.pdf\",\"expectedVersion\":0}"))
        .andExpect(status().isOk());
  }

  private UUID applicationFor(UUID ownerId) {
    var owner = users.findById(ownerId).orElseThrow();
    return applications.create(owner, TestDrafts.payload("Bride"), NOW).id();
  }

  private MobileLogin mobileLogin(String mobile) {
    var challenge = challenges.issue(mobile, ClientType.MOBILE, source("mobile-" + mobile));
    var credentials = authentication.verify(challenge.challengeRef(), "123456");
    return new MobileLogin("Bearer " + credentials.sessionCredential(), credentials.principal().userId());
  }

  private WebLogin webLogin(String mobile) {
    var challenge = challenges.issue(mobile, ClientType.WEB, source("web-" + mobile));
    var credentials = authentication.verify(challenge.challengeRef(), "123456");
    return new WebLogin(credentials.principal().userId(),
        new Cookie(properties.sessionCookieName(), credentials.sessionCredential()),
        new Cookie(properties.csrfCookieName(), credentials.csrfCredential()));
  }

  private RequestSourceKey source(String value) {
    return RequestSourceKey.fromTrustedInput(value, new CredentialHasher(), properties);
  }

  private record MobileLogin(String authorization, UUID userId) {}

  private record WebLogin(UUID userId, Cookie sessionCookie, Cookie csrfCookie) {}
}
