package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.automarriage.PostgresIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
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
class WebAuthenticationApiTest extends PostgresIntegrationTest {
  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearData() {
    jdbc.update("delete from certificates");
    jdbc.update("delete from application_history");
    jdbc.update("delete from marriage_applications");
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
  }

  @Test
  void webVerificationSetsHttpOnlySessionAndReadableCsrfCookiesWithoutJsonCredentials()
      throws Exception {
    String challengeRef = issue("9876543210", "WEB");

    var response = mockMvc.perform(post("/api/auth/otp-challenges/{challengeRef}/verify", challengeRef)
            .contentType(APPLICATION_JSON).content("{\"otp\":\"123456\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").doesNotExist())
        .andExpect(jsonPath("$.sessionCredential").doesNotExist())
        .andExpect(jsonPath("$.csrfCredential").doesNotExist())
        .andExpect(jsonPath("$.clientType").value("WEB"))
        .andReturn().getResponse();

    var cookies = response.getHeaders(HttpHeaders.SET_COOKIE);
    assertThat(cookies).anyMatch(value -> value.contains("AMRS_SESSION=")
        && value.contains("HttpOnly") && value.contains("SameSite=Lax"));
    assertThat(cookies).anyMatch(value -> value.contains("AMRS_CSRF=")
        && value.contains("SameSite=Lax") && !value.contains("HttpOnly"));
  }

  @Test
  void webSessionResolvesAndAuthenticatesProtectedApplicationAccess() throws Exception {
    var credentials = webCredentials("9876543211");

    mockMvc.perform(get("/api/auth/session").cookie(credentials.sessionCookie()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mobileNumber").value("9876543211"))
        .andExpect(jsonPath("$.clientType").value("WEB"));

    mockMvc.perform(post("/api/applications")
            .cookie(credentials.sessionCookie(), credentials.csrfCookie())
            .header("X-CSRF-Token", credentials.csrfCookie().getValue())
            .contentType(APPLICATION_JSON).content("{\"schemaVersion\":1}"))
        .andExpect(status().isOk());
  }

  @Test
  void webLogoutClearsCookiesAndIsIdempotent() throws Exception {
    var credentials = webCredentials("9876543212");

    var first = mockMvc.perform(post("/api/auth/logout")
            .cookie(credentials.sessionCookie(), credentials.csrfCookie())
            .header("X-CSRF-Token", credentials.csrfCookie().getValue()))
        .andExpect(status().isNoContent())
        .andReturn().getResponse();
    assertThat(first.getHeaders(HttpHeaders.SET_COOKIE)).anyMatch(
        value -> value.contains("AMRS_SESSION=") && value.contains("Max-Age=0"));
    assertThat(first.getHeaders(HttpHeaders.SET_COOKIE)).anyMatch(
        value -> value.contains("AMRS_CSRF=") && value.contains("Max-Age=0"));

    mockMvc.perform(post("/api/auth/logout")
            .cookie(credentials.sessionCookie(), credentials.csrfCookie())
            .header("X-CSRF-Token", credentials.csrfCookie().getValue()))
        .andExpect(status().isNoContent());
  }

  @Test
  void staleWebLogoutClearsBothCookiesWithoutCsrfButMobileBearerLogoutSetsNoCookies()
      throws Exception {
    var web = webCredentials("9876543213");
    jdbc.update("update auth_sessions set idle_expires_at = ? where credential_hash = ?",
        Timestamp.from(Instant.now().minusSeconds(1)), new CredentialHasher().hash(web.sessionCookie().getValue()));

    var staleLogout = mockMvc.perform(post("/api/auth/logout")
            .cookie(web.sessionCookie(), web.csrfCookie()))
        .andExpect(status().isNoContent())
        .andReturn().getResponse();
    assertThat(staleLogout.getHeaders(HttpHeaders.SET_COOKIE)).anyMatch(
        value -> value.contains("AMRS_SESSION=") && value.contains("Max-Age=0"));
    assertThat(staleLogout.getHeaders(HttpHeaders.SET_COOKIE)).anyMatch(
        value -> value.contains("AMRS_CSRF=") && value.contains("Max-Age=0"));

    String mobileChallenge = issue("9876543214", "MOBILE");
    var mobileVerification = mockMvc.perform(post("/api/auth/otp-challenges/{challengeRef}/verify", mobileChallenge)
            .contentType(APPLICATION_JSON).content("{\"otp\":\"123456\"}"))
        .andExpect(status().isOk()).andReturn().getResponse();
    String token = objectMapper.readTree(mobileVerification.getContentAsString()).path("token").textValue();

    mockMvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isNoContent())
        .andExpect(result -> assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).isEmpty());
  }

  private String issue(String mobileNumber, String clientType) throws Exception {
    String response = mockMvc.perform(post("/api/auth/otp-challenges")
            .contentType(APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                Map.of("mobileNumber", mobileNumber, "clientType", clientType))))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    return objectMapper.readTree(response).path("challengeRef").textValue();
  }

  private WebCredentials webCredentials(String mobileNumber) throws Exception {
    String challengeRef = issue(mobileNumber, "WEB");
    var response = mockMvc.perform(post("/api/auth/otp-challenges/{challengeRef}/verify", challengeRef)
            .contentType(APPLICATION_JSON).content("{\"otp\":\"123456\"}"))
        .andExpect(status().isOk()).andReturn().getResponse();
    return new WebCredentials(response.getCookie("AMRS_SESSION"), response.getCookie("AMRS_CSRF"));
  }

  private record WebCredentials(Cookie sessionCookie, Cookie csrfCookie) {}
}
