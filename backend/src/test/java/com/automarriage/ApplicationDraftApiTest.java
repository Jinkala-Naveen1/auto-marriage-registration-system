package com.automarriage;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class ApplicationDraftApiTest extends PostgresIntegrationTest {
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
  void createReturnsTypedUnicodeDraft() throws Exception {
    mockMvc.perform(post("/api/applications")
            .header("Authorization", login("9777777701"))
            .contentType(APPLICATION_JSON)
            .content("{\"schemaVersion\":1,\"bride\":{\"legalName\":\"లక్ష్మి\"}}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.draft.bride.legalName").value("లక్ష్మి"))
        .andExpect(jsonPath("$.version").value(0));
  }

  @Test
  void unknownRequestFieldIsRejected() throws Exception {
    mockMvc.perform(post("/api/applications")
            .header("Authorization", login("9777777702"))
            .contentType(APPLICATION_JSON)
            .content("{\"schemaVersion\":1,\"unknown\":true}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
  }

  @Test
  void incompleteDraftCanBeCreatedAndCompletedAcrossWizardSteps() throws Exception {
    mockMvc.perform(post("/api/applications")
            .header("Authorization", login("9777777799"))
            .contentType(APPLICATION_JSON)
            .content("{\"schemaVersion\":1,\"bride\":{\"legalName\":\"\",\"mobileNumber\":\"\"},\"groom\":{\"legalName\":\"\",\"mobileNumber\":\"\"},\"witnesses\":[]}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("DRAFT"));
  }

  @Test
  void invalidSuppliedValueReturnsStableFieldErrors() throws Exception {
    mockMvc.perform(post("/api/applications")
            .header("Authorization", login("9777777703"))
            .contentType(APPLICATION_JSON)
            .content("{\"schemaVersion\":1,\"bride\":{\"legalName\":\"Sita\",\"dateOfBirth\":\"2999-01-01\"}}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("DRAFT_VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[0].code").value("DATE_IN_FUTURE"))
        .andExpect(jsonPath("$.errors[0].field").value("bride.dateOfBirth"));
  }

  @Test
  void mineReturnsPrivacySafeSummaries() throws Exception {
    String authorization = login("9777777704");
    mockMvc.perform(post("/api/applications")
            .header("Authorization", authorization)
            .contentType(APPLICATION_JSON)
            .content("""
                {"schemaVersion":1,"bride":{"legalName":"Sita","identity":{"type":"AADHAAR_LAST4","value":"1234"},
                "address":{"line1":"Private home"}},"groom":{"legalName":"Ram"}}
                """))
        .andExpect(status().isOk());

    mockMvc.perform(get("/api/applications/mine").header("Authorization", authorization))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].brideName").value("Sita"))
        .andExpect(jsonPath("$[0].groomName").value("Ram"))
        .andExpect(jsonPath("$[0].draft").doesNotExist())
        .andExpect(jsonPath("$[0].identity").doesNotExist())
        .andExpect(jsonPath("$[0].address").doesNotExist());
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
