package com.automarriage.snapshot;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.automarriage.PostgresIntegrationTest;
import com.automarriage.evidence.EvidenceType;
import com.automarriage.storage.DocumentStorage;
import com.automarriage.storage.StoredDocument;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class SubmissionSnapshotApiTest extends PostgresIntegrationTest {
  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @MockitoBean DocumentStorage storage;

  @BeforeEach
  void clearApplications() {
    jdbc.update("delete from certificates");
    jdbc.update("delete from operation_idempotency");
    jdbc.update("delete from application_history");
    jdbc.update("delete from marriage_applications");
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
  }

  @Test
  void ownerReadsTheSubmittedSnapshotWithoutStorageDetailsOrUnmaskedIdentity() throws Exception {
    String token = login("9799999901");
    String id = create(token, readyDraft());
    submitWithDocuments(token, id);

    mockMvc.perform(get("/api/applications/{id}/submissions/latest", id)
            .header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.submissionNumber").value(1))
        .andExpect(jsonPath("$.status").value("SUBMITTED"))
        .andExpect(jsonPath("$.draft.bride.identity.value").value("********9012"))
        .andExpect(jsonPath("$.documents[0].storageReference").doesNotExist())
        .andExpect(jsonPath("$.documents[0].sha256").doesNotExist())
        .andExpect(jsonPath("$.availableVersions[0].submissionNumber").value(1));

    mockMvc.perform(get("/api/applications/{id}/submissions/1", id)
            .header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.submissionNumber").value(1));
  }

  @Test
  void anotherCitizenAndAnonymousRequestsGetNonEnumeratingResponses() throws Exception {
    String token = login("9799999902");
    String id = create(token, readyDraft());
    submitWithDocuments(token, id);

    mockMvc.perform(get("/api/applications/{id}/submissions/latest", id)
            .header(HttpHeaders.AUTHORIZATION, login("9799999903")))
        .andExpect(status().isNotFound());
    mockMvc.perform(get("/api/applications/{id}/submissions/latest", id))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void draftApplicationWithNoSubmissionReturnsNotSubmittedConflict() throws Exception {
    String token = login("9799999904");
    String id = create(token, readyDraft());

    mockMvc.perform(get("/api/applications/{id}/submissions/latest", id)
            .header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("APPLICATION_NOT_SUBMITTED"));
  }

  @Test
  void inlineAndAttachmentDocumentResponsesUseSafeHeaders() throws Exception {
    String token = login("9799999905");
    String id = create(token, readyDraft());
    submitWithDocuments(token, id);
    byte[] pdf = "%PDF-1.7 private".getBytes(StandardCharsets.US_ASCII);
    when(storage.open("storage/BRIDE_IDENTITY")).thenReturn(new ByteArrayInputStream(pdf));

    mockMvc.perform(get("/api/applications/{id}/submissions/1/documents/{type}", id, "BRIDE_IDENTITY")
            .param("disposition", "inline")
            .header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(status().isOk())
        .andExpect(content().bytes(pdf))
        .andExpect(header().string("Content-Disposition", "inline; filename=\"bride_identity.pdf\""))
        .andExpect(header().string("Cache-Control", "private, no-store"))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"));

    when(storage.open("storage/BRIDE_IDENTITY")).thenReturn(new ByteArrayInputStream(pdf));
    mockMvc.perform(get("/api/applications/{id}/submissions/1/documents/{type}", id, "BRIDE_IDENTITY")
            .param("disposition", "attachment")
            .header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Disposition", "attachment; filename=\"bride_identity.pdf\""));
  }

  @Test
  void invalidDispositionIsRejected() throws Exception {
    String token = login("9799999906");
    String id = create(token, readyDraft());
    submitWithDocuments(token, id);

    mockMvc.perform(get("/api/applications/{id}/submissions/1/documents/{type}", id, "BRIDE_IDENTITY")
            .param("disposition", "bogus")
            .header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(status().isBadRequest());
  }

  private void submitWithDocuments(String token, String id) throws Exception {
    when(storage.put(any(), any(), any(), any(Long.class))).thenAnswer(invocation -> {
      EvidenceType type = invocation.getArgument(1);
      return new StoredDocument("storage/" + type.name(), "a".repeat(64), 1024);
    });
    for (var type : EvidenceType.values()) {
      mockMvc.perform(multipart("/api/applications/{id}/documents/{type}", id, type)
              .file(new MockMultipartFile("file", type.name().toLowerCase() + ".pdf",
                  "application/pdf", "%PDF-1.7".getBytes(StandardCharsets.US_ASCII)))
              .param("expectedVersion", "0")
              .with(request -> { request.setMethod("PUT"); return request; })
              .header(HttpHeaders.AUTHORIZATION, token))
          .andExpect(status().isOk());
    }
    mockMvc.perform(put("/api/applications/{id}/declarations", id)
            .header(HttpHeaders.AUTHORIZATION, token)
            .contentType(APPLICATION_JSON)
            .content("{\"acceptedDeclarations\":[\"INFORMATION_ACCURATE\",\"BOTH_PARTIES_CONSENT\"]}"))
        .andExpect(status().isOk());
    mockMvc.perform(post("/api/applications/{id}/submit", id)
            .header(HttpHeaders.AUTHORIZATION, token)
            .header(HttpHeaders.IF_MATCH, "\"0\"")
            .header("Idempotency-Key", "snapshot-api-" + id))
        .andExpect(status().isOk());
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
            .content(objectMapper.writeValueAsString(Map.of("mobileNumber", mobile, "otp", "123456"))))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    return "Bearer " + objectMapper.readTree(response).path("token").textValue();
  }

  private static Map<String, Object> readyDraft() {
    return Map.of(
        "schemaVersion", 1,
        "bride", Map.of("legalName", "Bride", "dateOfBirth", "2000-01-01",
            "identity", Map.of("type", "AADHAAR", "value", "123456789012")),
        "groom", Map.of("legalName", "Groom", "dateOfBirth", "1999-01-01"),
        "marriage", Map.of(
            "marriageDate", "2026-08-09", "venue", "Venue", "place", "Hyderabad"),
        "witnesses", new Object[] {
            Map.of("legalName", "Witness One"), Map.of("legalName", "Witness Two")});
  }
}
