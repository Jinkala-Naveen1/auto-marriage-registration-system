package com.automarriage.status;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.automarriage.PostgresIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ApplicationStatusApiTest extends PostgresIntegrationTest {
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
  void ownerSeesAnOrderedPrivacySafeCitizenTimeline() throws Exception {
    String authorization = login("9777777711");
    String createResponse = mockMvc.perform(post("/api/applications")
            .header("Authorization", authorization)
            .contentType(APPLICATION_JSON)
            .content("{\"schemaVersion\":1,\"bride\":{\"legalName\":\"Sita\"},\"groom\":{\"legalName\":\"Ram\"}}"))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    JsonNode created = objectMapper.readTree(createResponse);

    mockMvc.perform(get("/api/applications/{id}/status", created.path("id").textValue())
            .header("Authorization", authorization))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.applicationNumber").value(created.path("applicationNumber").textValue()))
        .andExpect(jsonPath("$.status").value("DRAFT"))
        .andExpect(jsonPath("$.nextAction").value("CONTINUE_EDITING"))
        .andExpect(jsonPath("$.timeline[0].eventType").value("APPLICATION_CREATED"))
        .andExpect(jsonPath("$.timeline[0].actorCategory").value("CITIZEN"))
        .andExpect(jsonPath("$.timeline[0].occurredAt").isNotEmpty())
        .andExpect(jsonPath("$.actorId").doesNotExist())
        .andExpect(jsonPath("$.comment").doesNotExist())
        .andExpect(jsonPath("$.reason").doesNotExist())
        .andExpect(jsonPath("$.payload").doesNotExist())
        .andExpect(jsonPath("$.draft").doesNotExist())
        .andExpect(jsonPath("$.ownerId").doesNotExist())
        .andExpect(jsonPath("$.timeline[0].actorId").doesNotExist())
        .andExpect(jsonPath("$.timeline[0].comment").doesNotExist());
  }

  @Test
  void anotherCitizenCannotReadTheStatus() throws Exception {
    String ownerAuthorization = login("9777777712");
    String createResponse = mockMvc.perform(post("/api/applications")
            .header("Authorization", ownerAuthorization)
            .contentType(APPLICATION_JSON)
            .content("{\"schemaVersion\":1}"))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    String id = objectMapper.readTree(createResponse).path("id").textValue();

    mockMvc.perform(get("/api/applications/{id}/status", id)
            .header("Authorization", login("9777777713")))
        .andExpect(status().isForbidden());
  }

  private String login(String mobile) throws Exception {
    String response = mockMvc.perform(post("/api/auth/verify-otp")
            .contentType(APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(Map.of("mobileNumber", mobile, "otp", "123456"))))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    return "Bearer " + objectMapper.readTree(response).path("token").textValue();
  }
}
