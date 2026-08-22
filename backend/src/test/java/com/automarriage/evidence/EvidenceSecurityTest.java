package com.automarriage.evidence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.automarriage.PostgresIntegrationTest;
import com.automarriage.auth.AuthenticationService;
import com.automarriage.auth.ClientType;
import com.automarriage.auth.OtpChallengeService;
import com.automarriage.auth.RequestSourceKey;
import com.automarriage.auth.AuthProperties;
import com.automarriage.auth.CredentialHasher;
import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcUserRepository;
import java.time.Instant;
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
class EvidenceSecurityTest extends PostgresIntegrationTest {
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
  void rejectedPathsUrlsAndCredentialsAreNotEchoedOrPersisted(CapturedOutput output) throws Exception {
    var login = login("9777777791");
    var application = applications.create(users.findById(login.userId()).orElseThrow(),
        TestDrafts.payload("Bride"), Instant.now());
    String path = "../private/identity.pdf";
    String url = "https://secret.invalid/identity.pdf";

    String pathBody = mockMvc.perform(put("/api/applications/{id}/evidence/BRIDE_IDENTITY", application.id())
            .header(HttpHeaders.AUTHORIZATION, login.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"originalFilename\":\"" + path + "\",\"expectedVersion\":0}"))
        .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();
    String urlBody = mockMvc.perform(put("/api/applications/{id}/evidence/BRIDE_IDENTITY", application.id())
            .header(HttpHeaders.AUTHORIZATION, login.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"originalFilename\":\"id.pdf\",\"expectedVersion\":0,\"url\":\"" + url + "\"}"))
        .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();

    assertThat(pathBody).doesNotContain(path, login.authorization());
    assertThat(urlBody).doesNotContain(url, login.authorization());
    assertThat(output.getAll()).doesNotContain(path, url, login.authorization());
    assertThat(jdbc.queryForObject("select count(*) from application_documents", Integer.class)).isZero();
  }

  @Test
  void persistenceContainsOnlyValidatedFilenameAndGeneratedReference() throws Exception {
    var login = login("9777777792");
    var application = applications.create(users.findById(login.userId()).orElseThrow(),
        TestDrafts.payload("Bride"), Instant.now());

    mockMvc.perform(put("/api/applications/{id}/evidence/BRIDE_IDENTITY", application.id())
            .header(HttpHeaders.AUTHORIZATION, login.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"originalFilename\":\"Bride-ID 2026.pdf\",\"expectedVersion\":0}"))
        .andExpect(status().isOk());

    var row = jdbc.queryForMap("select original_filename, document_reference from application_documents");
    assertThat(row.get("original_filename")).isEqualTo("Bride-ID 2026.pdf");
    assertThat(row.get("document_reference").toString()).matches("[A-Za-z0-9_-]{43}");
  }

  private Login login(String mobile) {
    var source = RequestSourceKey.fromTrustedInput("security-" + mobile, new CredentialHasher(), properties);
    var challenge = challenges.issue(mobile, ClientType.MOBILE, source);
    var credentials = authentication.verify(challenge.challengeRef(), "123456");
    return new Login("Bearer " + credentials.sessionCredential(), credentials.principal().userId());
  }

  private record Login(String authorization, java.util.UUID userId) {}
}
