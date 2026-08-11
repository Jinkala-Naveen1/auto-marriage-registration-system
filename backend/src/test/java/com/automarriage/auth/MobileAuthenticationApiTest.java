package com.automarriage.auth;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.automarriage.PostgresIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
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
class MobileAuthenticationApiTest extends PostgresIntegrationTest {
  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearAuthenticationData() {
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
  }

  @Test
  void mobileVerificationReturnsBearerBackedByDurableSession() throws Exception {
    String challengeRef = issue("9876543213");
    String response = mockMvc.perform(post("/api/auth/otp-challenges/{challengeRef}/verify", challengeRef)
            .contentType(APPLICATION_JSON).content("{\"otp\":\"123456\"}"))
        .andExpect(status().isOk())
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
        .andExpect(jsonPath("$.token").isNotEmpty())
        .andExpect(jsonPath("$.role").value("CITIZEN"))
        .andExpect(jsonPath("$.clientType").value("MOBILE"))
        .andReturn().getResponse().getContentAsString();
    String token = objectMapper.readTree(response).path("token").textValue();

    mockMvc.perform(get("/api/auth/session").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mobileNumber").value("9876543213"));

    mockMvc.perform(post("/api/applications").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .contentType(APPLICATION_JSON).content("{\"schemaVersion\":1}"))
        .andExpect(status().isOk());
  }

  @Test
  void mobileLogoutDoesNotClearBrowserCookies() throws Exception {
    String token = verify(issue("9876543215"));

    mockMvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isNoContent())
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
  }

  @Test
  void deprecatedMobileVerifyReturnsBearerFromTheCanonicalSessionFlow() throws Exception {
    String response = mockMvc.perform(post("/api/auth/verify-otp")
            .contentType(APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                Map.of("mobileNumber", "9876543214", "otp", "123456"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").isNotEmpty())
        .andExpect(jsonPath("$.role").value("CITIZEN"))
        .andReturn().getResponse().getContentAsString();
    String token = objectMapper.readTree(response).path("token").textValue();

    mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mobileNumber").value("9876543214"));
  }

  @Test
  void invalidAuthenticationRequestUsesTheStableErrorCode() throws Exception {
    mockMvc.perform(post("/api/auth/otp-challenges")
            .contentType(APPLICATION_JSON)
            .content("{\"mobileNumber\":\"invalid\",\"clientType\":\"MOBILE\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_AUTH_REQUEST"));
  }

  @Test
  void malformedCanonicalVerificationPathUsesTheStableAuthenticationErrorCode() throws Exception {
    mockMvc.perform(post("/api/auth/otp-challenges/not-a-uuid/verify")
            .contentType(APPLICATION_JSON).content("{\"otp\":\"123456\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_AUTH_REQUEST"));
  }

  private String issue(String mobileNumber) throws Exception {
    String response = mockMvc.perform(post("/api/auth/otp-challenges")
            .contentType(APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                Map.of("mobileNumber", mobileNumber, "clientType", "MOBILE"))))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    return objectMapper.readTree(response).path("challengeRef").textValue();
  }

  private String verify(String challengeRef) throws Exception {
    String response = mockMvc.perform(post("/api/auth/otp-challenges/{challengeRef}/verify", challengeRef)
            .contentType(APPLICATION_JSON).content("{\"otp\":\"123456\"}"))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    return objectMapper.readTree(response).path("token").textValue();
  }
}
