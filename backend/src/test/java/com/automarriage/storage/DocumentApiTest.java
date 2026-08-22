package com.automarriage.storage;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.automarriage.PostgresIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;

@SpringBootTest
@AutoConfigureMockMvc
class DocumentApiTest extends PostgresIntegrationTest {
  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @MockitoBean DocumentStorage storage;

  @BeforeEach
  void clearApplications() {
    jdbc.update("delete from certificates");
    jdbc.update("delete from application_history");
    jdbc.update("delete from application_documents");
    jdbc.update("delete from marriage_applications");
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
  }

  @Test
  void ownerUploadsAndStreamsWithoutReceivingStorageReference() throws Exception {
    String authorization = login("9777777721");
    String id = createApplication(authorization);
    byte[] pdf = "%PDF-1.7 private".getBytes(StandardCharsets.US_ASCII);
    when(storage.put(any(), any(), any(), any(Long.class)))
        .thenReturn(new StoredDocument("private/object-key", "a".repeat(64), pdf.length));

    mockMvc.perform(multipart("/api/applications/{id}/documents/{type}", id, "BRIDE_IDENTITY")
            .file(new MockMultipartFile("file", "identity.pdf", "application/pdf", pdf))
            .param("expectedVersion", "0")
            .with(request -> { request.setMethod("PUT"); return request; })
            .header("Authorization", authorization))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.type").value("BRIDE_IDENTITY"))
        .andExpect(jsonPath("$.originalFilename").value("identity.pdf"))
        .andExpect(jsonPath("$.detectedMediaType").value("application/pdf"))
        .andExpect(jsonPath("$.sizeBytes").value(pdf.length))
        .andExpect(jsonPath("$.version").value(1))
        .andExpect(jsonPath("$.storageReference").doesNotExist())
        .andExpect(jsonPath("$.sha256").doesNotExist())
        .andExpect(jsonPath("$.reference").doesNotExist());

    when(storage.open("private/object-key")).thenReturn(new ByteArrayInputStream(pdf));
    mockMvc.perform(get("/api/applications/{id}/documents/{type}", id, "BRIDE_IDENTITY")
            .header("Authorization", authorization))
        .andExpect(status().isOk())
        .andExpect(content().bytes(pdf))
        .andExpect(header().string("Content-Type", "application/pdf"))
        .andExpect(header().string("Content-Disposition", "inline; filename=\"identity.pdf\""))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(header().string("Cache-Control", "private, no-store"));
  }

  @Test
  void anotherCitizenCannotStreamAnOwnersDocument() throws Exception {
    String owner = login("9777777722");
    String id = createApplication(owner);
    byte[] pdf = "%PDF-1.7 private".getBytes(StandardCharsets.US_ASCII);
    when(storage.put(any(), any(), any(), any(Long.class)))
        .thenReturn(new StoredDocument("private/key", "b".repeat(64), pdf.length));
    mockMvc.perform(multipart("/api/applications/{id}/documents/{type}", id, "BRIDE_IDENTITY")
            .file(new MockMultipartFile("file", "identity.pdf", "application/pdf", pdf))
            .param("expectedVersion", "0")
            .with(request -> { request.setMethod("PUT"); return request; })
            .header("Authorization", owner)).andExpect(status().isOk());

    mockMvc.perform(get("/api/applications/{id}/documents/{type}", id, "BRIDE_IDENTITY")
            .header("Authorization", login("9777777723")))
        .andExpect(status().isNotFound());
  }

  @Test
  void staleReplacementDeletesTheUnreferencedNewObject() throws Exception {
    String authorization = login("9777777724");
    String id = createApplication(authorization);
    byte[] pdf = "%PDF-1.7 private".getBytes(StandardCharsets.US_ASCII);
    when(storage.put(any(), any(), any(), any(Long.class)))
        .thenReturn(new StoredDocument("private/key-1", "c".repeat(64), pdf.length))
        .thenReturn(new StoredDocument("private/key-2", "d".repeat(64), pdf.length));
    upload(id, authorization, pdf, 0).andExpect(status().isOk());

    upload(id, authorization, pdf, 0).andExpect(status().isConflict());
    verify(storage).delete("private/key-2");
  }

  @Test
  void ownerDeletesAStoredDocumentBeforeSubmission() throws Exception {
    String authorization = login("9777777725");
    String id = createApplication(authorization);
    byte[] pdf = "%PDF-1.7 private".getBytes(StandardCharsets.US_ASCII);
    when(storage.put(any(), any(), any(), any(Long.class)))
        .thenReturn(new StoredDocument("private/delete-key", "e".repeat(64), pdf.length));
    upload(id, authorization, pdf, 0).andExpect(status().isOk());

    mockMvc.perform(delete("/api/applications/{id}/documents/{type}", id, "BRIDE_IDENTITY")
            .param("expectedVersion", "1").header("Authorization", authorization))
        .andExpect(status().isNoContent());
    verify(storage).delete("private/delete-key");
    mockMvc.perform(get("/api/applications/{id}/documents/{type}", id, "BRIDE_IDENTITY")
            .header("Authorization", authorization)).andExpect(status().isNotFound());
  }

  private org.springframework.test.web.servlet.ResultActions upload(
      String id, String authorization, byte[] bytes, long expectedVersion) throws Exception {
    return mockMvc.perform(multipart("/api/applications/{id}/documents/{type}", id, "BRIDE_IDENTITY")
        .file(new MockMultipartFile("file", "identity.pdf", "application/pdf", bytes))
        .param("expectedVersion", Long.toString(expectedVersion))
        .with(request -> { request.setMethod("PUT"); return request; })
        .header("Authorization", authorization));
  }

  private String createApplication(String authorization) throws Exception {
    String response = mockMvc.perform(post("/api/applications")
            .header("Authorization", authorization)
            .contentType("application/json").content("{\"schemaVersion\":1}"))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    return objectMapper.readTree(response).path("id").textValue();
  }

  private String login(String mobile) throws Exception {
    String response = mockMvc.perform(post("/api/auth/verify-otp")
            .contentType("application/json")
            .content(objectMapper.writeValueAsString(Map.of("mobileNumber", mobile, "otp", "123456"))))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    return "Bearer " + objectMapper.readTree(response).path("token").textValue();
  }
}
