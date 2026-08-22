package com.automarriage;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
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
class SubmissionApiTest extends PostgresIntegrationTest {
  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearData() {
    jdbc.update("delete from certificates");
    jdbc.update("delete from operation_idempotency");
    jdbc.update("delete from application_history");
    jdbc.update("delete from marriage_applications");
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
  }

  @Test
  void submissionRequiresBothPreconditionHeaders() throws Exception {
    var token = login("9777777701");
    var id = create(token, readyDraft());

    mockMvc.perform(post("/api/applications/{id}/submit", id)
            .header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(status().isPreconditionRequired());

    mockMvc.perform(post("/api/applications/{id}/submit", id)
            .header(HttpHeaders.AUTHORIZATION, token)
            .header(HttpHeaders.IF_MATCH, "\"0\""))
        .andExpect(status().isPreconditionRequired());
  }

  @Test
  void malformedIdempotencyKeyReturnsStableError() throws Exception {
    var token = login("9777777702");
    var id = create(token, readyDraft());

    mockMvc.perform(post("/api/applications/{id}/submit", id)
            .header(HttpHeaders.AUTHORIZATION, token)
            .header(HttpHeaders.IF_MATCH, "\"0\"")
            .header("Idempotency-Key", "bad key"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_IDEMPOTENCY_KEY"));
  }

  @Test
  void incompleteDraftReturnsSortedSubmissionViolations() throws Exception {
    var token = login("9777777703");
    var id = create(token, Map.of("schemaVersion", 1));

    mockMvc.perform(post("/api/applications/{id}/submit", id)
            .header(HttpHeaders.AUTHORIZATION, token)
            .header(HttpHeaders.IF_MATCH, "\"0\"")
            .header("Idempotency-Key", "submit-key-203"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("SUBMISSION_NOT_READY"))
        .andExpect(jsonPath("$.errors[0].field").value("bride.dateOfBirth"));
  }

  @Test
  void identicalReplayReturnsTheCanonicalResponse() throws Exception {
    var token = login("9777777704");
    var id = create(token, readyDraft());
    prepareSubmissionRequirements(token, id);

    String first = submit(token, id, "submit-key-204")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("SUBMITTED"))
        .andReturn().getResponse().getContentAsString();
    submit(token, id, "submit-key-204")
        .andExpect(status().isOk())
        .andExpect(content().string(first));
    assertThat(jdbc.queryForObject(
        "select count(*) from application_history where application_id = cast(? as uuid) and to_status = 'SUBMITTED'",
        Integer.class, id)).isEqualTo(1);
  }

  @Test
  void reusingAKeyForAnotherVersionReturnsStableConflict() throws Exception {
    var token = login("9777777705");
    var id = create(token, readyDraft());
    prepareSubmissionRequirements(token, id);
    submit(token, id, "submit-key-205").andExpect(status().isOk());

    mockMvc.perform(post("/api/applications/{id}/submit", id)
            .header(HttpHeaders.AUTHORIZATION, token)
            .header(HttpHeaders.IF_MATCH, "\"1\"")
            .header("Idempotency-Key", "submit-key-205"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
  }

  @Test
  void differentKeysRacingOnOneVersionReturnOneSuccessAndOneStableConflict() throws Exception {
    var token = login("9777777706");
    var id = create(token, readyDraft());
    prepareSubmissionRequirements(token, id);
    var start = new CountDownLatch(1);
    try (var executor = Executors.newFixedThreadPool(2)) {
      var first = executor.submit(() -> concurrentSubmit(token, id, "submit-key-206", start));
      var second = executor.submit(() -> concurrentSubmit(token, id, "submit-key-207", start));
      start.countDown();
      var responses = new int[] {
          first.get(10, TimeUnit.SECONDS).getResponse().getStatus(),
          second.get(10, TimeUnit.SECONDS).getResponse().getStatus()};
      assertThat(responses).containsExactlyInAnyOrder(200, 409);
      var conflict = responses[0] == 409 ? first.get() : second.get();
      assertThat(objectMapper.readTree(conflict.getResponse().getContentAsString()).path("code").textValue())
          .isEqualTo("STALE_APPLICATION_VERSION");
      assertThat(jdbc.queryForObject(
          "select count(*) from application_history where application_id = cast(? as uuid) and to_status = 'SUBMITTED'",
          Integer.class, id)).isEqualTo(1);
    }
  }

  @Test
  void registrarDecisionFromAnInvalidSourceUsesTheLifecycleError() throws Exception {
    var citizen = login("9777777707");
    var registrar = login("9000000000");
    var id = create(citizen, readyDraft());

    mockMvc.perform(post("/api/registrar/applications/{id}/approve", id)
            .header(HttpHeaders.AUTHORIZATION, registrar))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("INVALID_LIFECYCLE_TRANSITION"));
  }

  private org.springframework.test.web.servlet.MvcResult concurrentSubmit(
      String token, String id, String key, CountDownLatch start) throws Exception {
    start.await(5, TimeUnit.SECONDS);
    return submit(token, id, key).andReturn();
  }

  private org.springframework.test.web.servlet.ResultActions submit(
      String token, String id, String key) throws Exception {
    return mockMvc.perform(post("/api/applications/{id}/submit", id)
        .header(HttpHeaders.AUTHORIZATION, token)
        .header(HttpHeaders.IF_MATCH, "\"0\"")
        .header("Idempotency-Key", key));
  }

  private String create(String token, Map<String, Object> draft) throws Exception {
    String response = mockMvc.perform(post("/api/applications")
            .header(HttpHeaders.AUTHORIZATION, token)
            .contentType(APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(draft)))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    return objectMapper.readTree(response).path("id").textValue();
  }

  private String login(String mobile) throws Exception {
    String response = mockMvc.perform(post("/api/auth/verify-otp")
            .contentType(APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                Map.of("mobileNumber", mobile, "otp", "123456"))))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    return "Bearer " + objectMapper.readTree(response).path("token").textValue();
  }

  private void prepareSubmissionRequirements(String token, String id) throws Exception {
    for (var type : com.automarriage.evidence.EvidenceType.values()) {
      mockMvc.perform(put("/api/applications/{id}/evidence/{type}", id, type)
              .header(HttpHeaders.AUTHORIZATION, token)
              .contentType(APPLICATION_JSON)
              .content("{\"originalFilename\":\"" + type.name().toLowerCase()
                  + ".pdf\",\"expectedVersion\":0}"))
          .andExpect(status().isOk());
    }
    mockMvc.perform(put("/api/applications/{id}/declarations", id)
            .header(HttpHeaders.AUTHORIZATION, token)
            .contentType(APPLICATION_JSON)
            .content("{\"acceptedDeclarations\":[\"INFORMATION_ACCURATE\",\"BOTH_PARTIES_CONSENT\"]}"))
        .andExpect(status().isOk());
  }

  private static Map<String, Object> readyDraft() {
    return Map.of(
        "schemaVersion", 1,
        "bride", Map.of("legalName", "Bride", "dateOfBirth", "2000-01-01"),
        "groom", Map.of("legalName", "Groom", "dateOfBirth", "1999-01-01"),
        "marriage", Map.of(
            "marriageDate", "2026-08-09", "venue", "Venue", "place", "Hyderabad"),
        "witnesses", new Object[] {
            Map.of("legalName", "Witness One"), Map.of("legalName", "Witness Two")});
  }
}
