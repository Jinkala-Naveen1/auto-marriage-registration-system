package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.automarriage.PostgresIntegrationTest;
import jakarta.servlet.http.Cookie;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class CsrfApiTest extends PostgresIntegrationTest {
  @Autowired MockMvc mockMvc;
  @Autowired AuthenticationService authentication;
  @Autowired OtpChallengeService challenges;
  @Autowired AuthProperties properties;
  @Autowired JdbcTemplate jdbc;

  private Cookie sessionCookie;
  private Cookie csrfCookie;
  private UUID webSessionId;
  private String mobileCredential;

  @BeforeEach
  void issueCredentials() {
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
    var webChallenge = challenges.issue("9876543210", ClientType.WEB, source("web"));
    var web = authentication.verify(webChallenge.challengeRef(), "123456");
    sessionCookie = new Cookie(properties.sessionCookieName(), web.sessionCredential());
    csrfCookie = new Cookie(properties.csrfCookieName(), web.csrfCredential());
    webSessionId = web.principal().sessionId();
    var mobileChallenge = challenges.issue("9876543211", ClientType.MOBILE, source("mobile"));
    mobileCredential = authentication.verify(mobileChallenge.challengeRef(), "123456")
        .sessionCredential();
  }

  @Test
  void cookieMutationRequiresMatchingCsrfCookieAndHeader() throws Exception {
    var before = setActiveSessionTiming();

    mockMvc.perform(post("/api/auth/logout").cookie(sessionCookie))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("CSRF_VALIDATION_FAILED"));

    assertThat(sessionTiming()).isEqualTo(before);
  }

  @Test
  void safeMethodsNeedNoCsrfTokenForCookieAuthenticatedRequests() throws Exception {
    mockMvc.perform(get("/api/auth/session").cookie(sessionCookie))
        .andExpect(status().isOk());
  }

  @Test
  void bearerOnlyUnsafeRequestsBypassBrowserCsrfValidation() throws Exception {
    mockMvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION,
            "Bearer " + mobileCredential))
        .andExpect(status().isNoContent());
  }

  @Test
  void mobileCredentialSuppliedInTheSessionCookieDoesNotBypassCsrfValidation() throws Exception {
    mockMvc.perform(post("/api/auth/logout")
            .cookie(new Cookie(properties.sessionCookieName(), mobileCredential)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("CSRF_VALIDATION_FAILED"));
  }

  @Test
  void mobileCredentialInSessionCookieWithMatchingCsrfValuesIsRejectedWithoutServerError()
      throws Exception {
    var mobileSessionCookie = new Cookie(properties.sessionCookieName(), mobileCredential);
    var matchingCsrfCookie = new Cookie(properties.csrfCookieName(), "mobile-csrf-token");

    mockMvc.perform(post("/api/auth/logout")
            .cookie(mobileSessionCookie, matchingCsrfCookie)
            .header("X-CSRF-Token", matchingCsrfCookie.getValue()))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("CSRF_VALIDATION_FAILED"));
  }

  @Test
  void matchingCsrfCookieAndHeaderAllowCookieMutation() throws Exception {
    var before = setActiveSessionTiming();

    mockMvc.perform(post("/api/auth/logout")
            .cookie(sessionCookie, csrfCookie).header("X-CSRF-Token", csrfCookie.getValue()))
        .andExpect(status().isNoContent());

    var after = sessionTiming();
    assertThat(after.lastUsedAt()).isAfter(before.lastUsedAt());
    assertThat(after.idleExpiresAt()).isEqualTo(after.lastUsedAt().plus(properties.sessionIdleTtl()));
  }

  @Test
  void cookieMutationRejectsMismatchedCsrfCookieAndHeader() throws Exception {
    mockMvc.perform(post("/api/auth/logout")
            .cookie(sessionCookie, csrfCookie).header("X-CSRF-Token", "different-csrf-token"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("CSRF_VALIDATION_FAILED"));
  }

  @Test
  void cookieMutationRejectsACsrfValueThatDoesNotMatchTheStoredSessionHash() throws Exception {
    jdbc.update("update auth_sessions set csrf_hash = ? where id = ?",
        new CredentialHasher().hash("different-csrf-token"), webSessionId);

    mockMvc.perform(post("/api/auth/logout")
            .cookie(sessionCookie, csrfCookie).header("X-CSRF-Token", csrfCookie.getValue()))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("CSRF_VALIDATION_FAILED"));
  }

  @Test
  void invalidCookieCredentialReturnsStableAuthenticationRequiredError() throws Exception {
    mockMvc.perform(post("/api/auth/logout")
            .cookie(new Cookie(properties.sessionCookieName(), "invalid-credential")))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
  }

  @Test
  void expiredCookieSessionCanLogOutIdempotentlyAndClearBrowserCookies() throws Exception {
    jdbc.update("update auth_sessions set idle_expires_at = ? where id = ?",
        Timestamp.from(Instant.now().minusSeconds(1)), webSessionId);

    mockMvc.perform(post("/api/auth/logout").cookie(sessionCookie))
        .andExpect(status().isNoContent())
        .andExpect(result -> assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
            .anyMatch(value -> value.contains(properties.sessionCookieName() + "=")
                && value.contains("Max-Age=0")));
  }

  @Test
  void revokedCookieSessionCanLogOutIdempotentlyAndClearBrowserCookies() throws Exception {
    jdbc.update("update auth_sessions set revoked_at = ? where id = ?",
        Timestamp.from(Instant.now()), webSessionId);

    mockMvc.perform(post("/api/auth/logout").cookie(sessionCookie))
        .andExpect(status().isNoContent())
        .andExpect(result -> assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
            .anyMatch(value -> value.contains(properties.csrfCookieName() + "=")
                && value.contains("Max-Age=0")));
  }

  @Test
  void expiredCookieDoesNotPreventIssuingANewPublicOtpChallenge() throws Exception {
    jdbc.update("update auth_sessions set idle_expires_at = ? where id = ?",
        Timestamp.from(Instant.now().minusSeconds(1)), webSessionId);

    mockMvc.perform(post("/api/auth/otp-challenges").cookie(sessionCookie)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"mobileNumber\":\"9876543222\",\"clientType\":\"WEB\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.challengeRef").exists());
  }

  @Test
  void revokedCookieDoesNotPreventVerifyingAPublicOtpChallenge() throws Exception {
    jdbc.update("update auth_sessions set revoked_at = ? where id = ?",
        Timestamp.from(Instant.now()), webSessionId);
    var challenge = challenges.issue("9876543223", ClientType.WEB, source("replacement"));

    mockMvc.perform(post("/api/auth/otp-challenges/{challengeRef}/verify", challenge.challengeRef())
            .cookie(sessionCookie).contentType(MediaType.APPLICATION_JSON)
            .content("{\"otp\":\"123456\"}"))
        .andExpect(status().isOk());
  }

  @Test
  void conflictingCookieAndBearerCredentialsReturnStableConflictError() throws Exception {
    mockMvc.perform(post("/api/auth/logout").cookie(sessionCookie)
            .header(HttpHeaders.AUTHORIZATION, "Bearer different-credential"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("CONFLICTING_AUTH_CREDENTIALS"));
  }

  private SessionTiming setActiveSessionTiming() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    var timing = new SessionTiming(now.minusSeconds(60), now.plusSeconds(300));
    jdbc.update("update auth_sessions set last_used_at = ?, idle_expires_at = ? where id = ?",
        Timestamp.from(timing.lastUsedAt()), Timestamp.from(timing.idleExpiresAt()), webSessionId);
    return timing;
  }

  private SessionTiming sessionTiming() {
    return jdbc.queryForObject("select last_used_at, idle_expires_at from auth_sessions where id = ?",
        (result, row) -> new SessionTiming(
            result.getObject("last_used_at", java.time.OffsetDateTime.class).toInstant(),
            result.getObject("idle_expires_at", java.time.OffsetDateTime.class).toInstant()),
        webSessionId);
  }

  private RequestSourceKey source(String value) {
    return RequestSourceKey.fromTrustedInput(value, new CredentialHasher(), properties);
  }

  private record SessionTiming(Instant lastUsedAt, Instant idleExpiresAt) {}
}
