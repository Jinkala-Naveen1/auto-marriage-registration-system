package com.automarriage.evidence;

import static org.springframework.http.MediaType.APPLICATION_JSON;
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
class DeclarationApiTest extends PostgresIntegrationTest {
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
  void partialDeclarationAcceptanceReturnsTheStableErrorWithoutPersistingRows() throws Exception {
    var citizen = mobileLogin("9777777731");
    var applicationId = applicationFor(citizen.userId());

    mockMvc.perform(put("/api/applications/{id}/declarations", applicationId)
            .header(HttpHeaders.AUTHORIZATION, citizen.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"acceptedDeclarations\":[\"INFORMATION_ACCURATE\"]}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("DECLARATION_REQUIRED"));
    org.assertj.core.api.Assertions.assertThat(jdbc.queryForObject(
        "select count(*) from application_declarations where application_id = ?", Integer.class,
        applicationId)).isZero();
  }

  @Test
  void bearerAndCookieCitizensCanAcceptBothDeclarations() throws Exception {
    var bearerCitizen = mobileLogin("9777777732");
    var cookieCitizen = webLogin("9777777733");
    var bearerApplication = applicationFor(bearerCitizen.userId());
    var cookieApplication = applicationFor(cookieCitizen.userId());
    String body = "{\"acceptedDeclarations\":[\"INFORMATION_ACCURATE\",\"BOTH_PARTIES_CONSENT\"]}";

    mockMvc.perform(put("/api/applications/{id}/declarations", bearerApplication)
            .header(HttpHeaders.AUTHORIZATION, bearerCitizen.authorization())
            .contentType(APPLICATION_JSON).content(body))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].type").value("BOTH_PARTIES_CONSENT"))
        .andExpect(jsonPath("$[1].type").value("INFORMATION_ACCURATE"));
    mockMvc.perform(put("/api/applications/{id}/declarations", cookieApplication)
            .cookie(cookieCitizen.sessionCookie(), cookieCitizen.csrfCookie())
            .header("X-CSRF-Token", cookieCitizen.csrfCookie().getValue())
            .contentType(APPLICATION_JSON).content(body))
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
