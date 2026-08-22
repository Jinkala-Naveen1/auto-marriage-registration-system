package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.automarriage.evidence.EvidenceType;
import com.fasterxml.jackson.databind.JsonNode;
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
class EvidenceWorkflowApiTest extends PostgresIntegrationTest {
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
  void completeCorrectionResubmissionApprovalAndPublicVerificationWorkflow() throws Exception {
    String citizen = login("9888888811");
    String registrar = login("9000000000");
    JsonNode created = json(mockMvc.perform(post("/api/applications")
        .header(HttpHeaders.AUTHORIZATION, citizen).contentType(APPLICATION_JSON)
        .content(objectMapper.writeValueAsString(readyDraft())))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    String id = created.path("id").textValue();

    provideAll(citizen, id, 0);
    acceptDeclarations(citizen, id);
    submit(citizen, id, created.path("version").asLong(), "workflow-submit-1")
        .andExpect(jsonPath("$.status").value("SUBMITTED"));

    mockMvc.perform(post("/api/registrar/applications/{id}/evidence/BRIDE_IDENTITY/review", id)
            .header(HttpHeaders.AUTHORIZATION, registrar).contentType(APPLICATION_JSON)
            .content("{\"status\":\"CORRECTION_REQUIRED\",\"note\":\"Provide a legible identity copy\",\"expectedVersion\":1}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
    JsonNode correction = json(mockMvc.perform(post("/api/registrar/applications/{id}/request-correction", id)
            .header(HttpHeaders.AUTHORIZATION, registrar).contentType(APPLICATION_JSON)
            .content("{\"reason\":\"Replace the bride identity evidence\"}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CORRECTION_REQUESTED"))
        .andReturn().getResponse().getContentAsString());
    assertThat(jdbc.queryForObject("select count(*) from application_declarations where application_id = cast(? as uuid)",
        Integer.class, id)).isZero();

    mockMvc.perform(put("/api/applications/{id}/evidence/BRIDE_IDENTITY", id)
            .header(HttpHeaders.AUTHORIZATION, citizen).contentType(APPLICATION_JSON)
            .content("{\"originalFilename\":\"bride-identity-replacement.pdf\",\"expectedVersion\":2}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(3))
        .andExpect(jsonPath("$.status").value("PROVIDED"));
    acceptDeclarations(citizen, id);
    submit(citizen, id, correction.path("version").asLong(), "workflow-submit-2")
        .andExpect(jsonPath("$.status").value("SUBMITTED"));

    for (var type : EvidenceType.values()) {
      long expected = type == EvidenceType.BRIDE_IDENTITY ? 3 : 1;
      mockMvc.perform(post("/api/registrar/applications/{id}/evidence/{type}/review", id, type)
              .header(HttpHeaders.AUTHORIZATION, registrar).contentType(APPLICATION_JSON)
              .content("{\"status\":\"ACCEPTED\",\"expectedVersion\":" + expected + "}"))
          .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACCEPTED"));
    }
    json(mockMvc.perform(post("/api/registrar/applications/{id}/approve", id)
            .header(HttpHeaders.AUTHORIZATION, registrar))
        .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"))
        .andReturn().getResponse().getContentAsString());

    JsonNode certificate = json(mockMvc.perform(get("/api/applications/{id}/certificate", id)
            .header(HttpHeaders.AUTHORIZATION, citizen))
        .andExpect(status().isOk()).andExpect(jsonPath("$.draft").value(true))
        .andReturn().getResponse().getContentAsString());
    String code = certificate.path("verificationCode").textValue();
    mockMvc.perform(get("/api/certificates/verify/{code}", code))
        .andExpect(status().isOk()).andExpect(jsonPath("$.applicationId").value(id))
        .andExpect(jsonPath("$.verificationCode").value(code));

    assertThat(jdbc.queryForObject("select count(*) from certificates where application_id = cast(? as uuid)",
        Integer.class, id)).isEqualTo(1);
    assertThat(jdbc.queryForList("select to_status from application_history where application_id = cast(? as uuid) order by occurred_at", String.class, id))
        .containsExactly("DRAFT", "SUBMITTED", "CORRECTION_REQUESTED", "SUBMITTED", "APPROVED");
  }

  private void provideAll(String authorization, String id, long expectedVersion) throws Exception {
    for (var type : EvidenceType.values()) {
      mockMvc.perform(put("/api/applications/{id}/evidence/{type}", id, type)
              .header(HttpHeaders.AUTHORIZATION, authorization).contentType(APPLICATION_JSON)
              .content("{\"originalFilename\":\"" + type.name().toLowerCase()
                  + ".pdf\",\"expectedVersion\":" + expectedVersion + "}"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.content").doesNotExist())
          .andExpect(jsonPath("$.path").doesNotExist())
          .andExpect(jsonPath("$.url").doesNotExist());
    }
  }

  private void acceptDeclarations(String authorization, String id) throws Exception {
    mockMvc.perform(put("/api/applications/{id}/declarations", id)
            .header(HttpHeaders.AUTHORIZATION, authorization).contentType(APPLICATION_JSON)
            .content("{\"acceptedDeclarations\":[\"INFORMATION_ACCURATE\",\"BOTH_PARTIES_CONSENT\"]}"))
        .andExpect(status().isOk()).andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(2)));
  }

  private org.springframework.test.web.servlet.ResultActions submit(
      String authorization, String id, long version, String key) throws Exception {
    return mockMvc.perform(post("/api/applications/{id}/submit", id)
        .header(HttpHeaders.AUTHORIZATION, authorization)
        .header(HttpHeaders.IF_MATCH, "\"" + version + "\"")
        .header("Idempotency-Key", key)).andExpect(status().isOk());
  }

  private String login(String mobile) throws Exception {
    String response = mockMvc.perform(post("/api/auth/verify-otp").contentType(APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(Map.of("mobileNumber", mobile, "otp", "123456"))))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    return "Bearer " + json(response).path("token").textValue();
  }

  private JsonNode json(String value) throws Exception {
    return objectMapper.readTree(value);
  }

  private static Map<String, Object> readyDraft() {
    return Map.of(
        "schemaVersion", 1,
        "bride", Map.of("legalName", "Bride", "dateOfBirth", "2000-01-01"),
        "groom", Map.of("legalName", "Groom", "dateOfBirth", "1999-01-01"),
        "marriage", Map.of("marriageDate", "2026-08-09", "venue", "Venue", "place", "Hyderabad"),
        "witnesses", new Object[] {Map.of("legalName", "Witness One"), Map.of("legalName", "Witness Two")});
  }
}
