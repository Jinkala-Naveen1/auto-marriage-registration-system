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
