package com.automarriage;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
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
class EndToEndApiTest extends PostgresIntegrationTest {
  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearApplications() {
    jdbc.update("delete from certificates");
    jdbc.update("delete from application_history");
    jdbc.update("delete from marriage_applications");
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
  }

  @Test
  void citizenCanPartiallySaveAndResumeTypedDraft() throws Exception {
    var citizen = login("9666666601");
    String created = mockMvc.perform(post("/api/applications")
            .header(HttpHeaders.AUTHORIZATION, citizen.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"schemaVersion\":1,\"bride\":{\"legalName\":\"Sita\"}}"))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    String id = objectMapper.readTree(created).path("id").textValue();

    String update = """
        {"schemaVersion":1,"bride":{"legalName":"Sita"},
         "progress":{"currentStep":"GROOM","completedSections":["BRIDE"]}}
        """;
    mockMvc.perform(put("/api/applications/{id}", id)
            .header(HttpHeaders.AUTHORIZATION, citizen.authorization())
            .header(HttpHeaders.IF_MATCH, "\"0\"")
            .contentType(APPLICATION_JSON)
            .content(update))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.draft.progress.currentStep").value("GROOM"))
        .andExpect(jsonPath("$.version").value(1));

    mockMvc.perform(get("/api/applications/{id}", id)
            .header(HttpHeaders.AUTHORIZATION, citizen.authorization()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.draft.bride.legalName").value("Sita"))
        .andExpect(jsonPath("$.draft.progress.completedSections[0]").value("BRIDE"))
        .andExpect(jsonPath("$.version").value(1));
  }

  @Test
  void anotherCitizenCannotReadOrUpdateDraft() throws Exception {
    var owner = login("9666666602");
    var other = login("9666666603");
    String created = mockMvc.perform(post("/api/applications")
            .header(HttpHeaders.AUTHORIZATION, owner.authorization())
            .contentType(APPLICATION_JSON)
            .content("{\"schemaVersion\":1}"))
        .andReturn().getResponse().getContentAsString();
    String id = objectMapper.readTree(created).path("id").textValue();

    mockMvc.perform(get("/api/applications/{id}", id)
            .header(HttpHeaders.AUTHORIZATION, other.authorization()))
        .andExpect(status().isForbidden());
    mockMvc.perform(put("/api/applications/{id}", id)
            .header(HttpHeaders.AUTHORIZATION, other.authorization())
            .header(HttpHeaders.IF_MATCH, "\"0\"")
            .contentType(APPLICATION_JSON)
            .content("{\"schemaVersion\":1}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void storedPrototypeDraftCanFollowItsExistingSubmissionPath() throws Exception {
    var citizen = login("9666666604");
    UUID id = UUID.randomUUID();
    Instant now = Instant.parse("2026-08-09T10:15:30Z");
    String legacy = """
        {"brideName":"Sita","groomName":"Ram","brideDateOfBirth":"2000-01-01",
         "groomDateOfBirth":"1999-01-01","marriageDate":"2026-01-02","venue":"Hyderabad",
         "address":"Telangana","witnesses":[{"name":"One"},{"name":"Two"}],
         "documentTypes":["BRIDE_ID","GROOM_ID","WITNESS_ID","MARRIAGE_PHOTO"]}
        """;
    jdbc.update(
        "insert into marriage_applications (id, application_number, owner_id, status, payload, version, created_at, updated_at) values (?, ?, ?, 'DRAFT', cast(? as jsonb), 0, ?, ?)",
        id, "MAR-1998", citizen.userId(), legacy, Timestamp.from(now), Timestamp.from(now));
    prepareSubmissionRequirements(citizen.authorization(), id);

    mockMvc.perform(post("/api/applications/{id}/submit", id)
            .header(HttpHeaders.AUTHORIZATION, citizen.authorization())
            .header(HttpHeaders.IF_MATCH, "\"0\"")
            .header("Idempotency-Key", "prototype-submit-key"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("SUBMITTED"))
        .andExpect(jsonPath("$.draft.bride.legalName").value("Sita"));
  }

  private Login login(String mobile) throws Exception {
    String response = mockMvc.perform(post("/api/auth/verify-otp")
            .contentType(APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(Map.of("mobileNumber", mobile, "otp", "123456"))))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    var json = objectMapper.readTree(response);
    return new Login("Bearer " + json.path("token").textValue(), UUID.fromString(json.path("userId").textValue()));
  }

  private void prepareSubmissionRequirements(String authorization, UUID id) throws Exception {
    for (var type : com.automarriage.evidence.EvidenceType.values()) {
      mockMvc.perform(put("/api/applications/{id}/evidence/{type}", id, type)
              .header(HttpHeaders.AUTHORIZATION, authorization)
              .contentType(APPLICATION_JSON)
              .content("{\"originalFilename\":\"" + type.name().toLowerCase()
                  + ".pdf\",\"expectedVersion\":0}"))
          .andExpect(status().isOk());
    }
    mockMvc.perform(put("/api/applications/{id}/declarations", id)
            .header(HttpHeaders.AUTHORIZATION, authorization)
            .contentType(APPLICATION_JSON)
            .content("{\"acceptedDeclarations\":[\"INFORMATION_ACCURATE\",\"BOTH_PARTIES_CONSENT\"]}"))
        .andExpect(status().isOk());
  }

  private record Login(String authorization, UUID userId) {}
}
