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
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class AuthenticationSecurityTest extends PostgresIntegrationTest {
  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearAuthenticationData() {
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
  }

  @Test
  void databaseAndErrorsNeverContainIssuedCredentialsOrOtp() throws Exception {
    String challengeRef = issue("9876543213");
    String token = verify(challengeRef);

    assertThat(jdbc.queryForObject("select credential_hash from auth_sessions limit 1", String.class))
        .doesNotContain(token)
        .matches("[0-9a-f]{64}");
    assertThat(jdbc.queryForObject("select otp_hash from otp_challenges limit 1", String.class))
        .doesNotContain("123456")
        .matches("[0-9a-f]{64}");

    String error = mockMvc.perform(get("/api/auth/session")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .cookie(new Cookie("AMRS_SESSION", "conflicting-cookie")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("CONFLICTING_AUTH_CREDENTIALS"))
        .andReturn().getResponse().getContentAsString();
    assertThat(error).doesNotContain(token).doesNotContain("123456");
  }

  @Test
  void runtimeLogsNeverContainRawOtpSessionBearerOrCsrfSecrets(CapturedOutput output)
      throws Exception {
    String invalidOtp = "000000";
    String invalidCsrf = "incorrect-csrf-token";
    String invalidBearer = "invalid-bearer-token";
    String mobileChallengeRef = issue("9876543214");
    String bearer = verify(mobileChallengeRef);
    mockMvc.perform(get("/api/auth/session").header(HttpHeaders.AUTHORIZATION, "Bearer " + bearer))
        .andExpect(status().isOk());

    String webChallengeRef = issue("9876543215", "WEB");
    var webVerification = mockMvc.perform(post("/api/auth/otp-challenges/{challengeRef}/verify", webChallengeRef)
            .contentType(APPLICATION_JSON).content("{\"otp\":\"123456\"}"))
        .andExpect(status().isOk())
        .andReturn().getResponse();
    Cookie sessionCookie = webVerification.getCookie("AMRS_SESSION");
    Cookie csrfCookie = webVerification.getCookie("AMRS_CSRF");

    mockMvc.perform(post("/api/auth/logout")
            .cookie(sessionCookie, csrfCookie)
            .header("X-CSRF-Token", invalidCsrf))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("CSRF_VALIDATION_FAILED"));
    mockMvc.perform(get("/api/auth/session")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + invalidBearer))
        .andExpect(status().isUnauthorized());
    String invalidOtpChallengeRef = issue("9876543216");
    mockMvc.perform(post("/api/auth/otp-challenges/{challengeRef}/verify", invalidOtpChallengeRef)
            .contentType(APPLICATION_JSON).content("{\"otp\":\"" + invalidOtp + "\"}"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("INVALID_OTP"));

    assertThat(output)
        .doesNotContain("123456")
        .doesNotContain(invalidOtp)
        .doesNotContain(bearer)
        .doesNotContain(sessionCookie.getValue())
        .doesNotContain(csrfCookie.getValue())
        .doesNotContain(invalidCsrf)
        .doesNotContain(invalidBearer);
  }

  private String issue(String mobileNumber) throws Exception {
    return issue(mobileNumber, "MOBILE");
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

  private String verify(String challengeRef) throws Exception {
    String response = mockMvc.perform(post("/api/auth/otp-challenges/{challengeRef}/verify", challengeRef)
            .contentType(APPLICATION_JSON).content("{\"otp\":\"123456\"}"))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    return objectMapper.readTree(response).path("token").textValue();
  }
}
