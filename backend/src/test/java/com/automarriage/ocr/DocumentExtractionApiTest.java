package com.automarriage.ocr;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.assertj.core.api.Assertions.assertThat;

import com.automarriage.PostgresIntegrationTest;
import com.automarriage.storage.DocumentStorage;
import com.automarriage.storage.StoredDocument;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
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
class DocumentExtractionApiTest extends PostgresIntegrationTest {
  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @MockitoBean DocumentStorage storage;
  @MockitoBean DocumentExtractionService extractionService;

  @BeforeEach
  void clearApplications() {
    jdbc.update("delete from document_extraction_results");
    jdbc.update("delete from certificates");
    jdbc.update("delete from application_history");
    jdbc.update("delete from application_documents");
    jdbc.update("delete from marriage_applications");
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
  }

  @Test
  void uploadingAnIdentityPhotoTransitionsThroughPendingToCompleteWithExtractedFields() throws Exception {
    String token = login("9755500001");
    String id = createApplication(token);
    byte[] jpeg = jpegBytes();
    when(storage.put(any(), any(), any(), any(Long.class)))
        .thenReturn(new StoredDocument("private/bride-identity", "a".repeat(64), jpeg.length));
    when(storage.open("private/bride-identity")).thenReturn(new ByteArrayInputStream(jpeg));
    when(extractionService.extract(any(), any(), any())).thenReturn(new ExtractedFields(
        "Anjali Rao", LocalDate.of(1996, 4, 12), "123456789012", "12 Lake View Road",
        "Hyderabad", "TELANGANA", "500001", null, null, null));

    mockMvc.perform(multipart("/api/applications/{id}/documents/{type}", id, "BRIDE_IDENTITY")
            .file(new MockMultipartFile("file", "identity.jpg", "image/jpeg", jpeg))
            .param("expectedVersion", "0")
            .with(request -> { request.setMethod("PUT"); return request; })
            .header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.processingStatus").value("OCR_PENDING"));

    JsonNode result = pollExtraction(id, "BRIDE_IDENTITY", token);
    assertThat(result.path("processingStatus").asText()).isEqualTo("OCR_COMPLETE");
    assertThat(result.path("fields").path("legalName").asText()).isEqualTo("Anjali Rao");
    assertThat(result.path("fields").path("identityValue").asText()).isEqualTo("123456789012");
  }

  @Test
  void extractionFailureDoesNotAffectTheAlreadySuccessfulUpload() throws Exception {
    String token = login("9755500002");
    String id = createApplication(token);
    byte[] jpeg = jpegBytes();
    when(storage.put(any(), any(), any(), any(Long.class)))
        .thenReturn(new StoredDocument("private/groom-identity", "b".repeat(64), jpeg.length));
    when(storage.open("private/groom-identity")).thenReturn(new ByteArrayInputStream(jpeg));
    when(extractionService.extract(any(), any(), any())).thenThrow(new RuntimeException("ocr broke"));

    mockMvc.perform(multipart("/api/applications/{id}/documents/{type}", id, "GROOM_IDENTITY")
            .file(new MockMultipartFile("file", "identity.jpg", "image/jpeg", jpeg))
            .param("expectedVersion", "0")
            .with(request -> { request.setMethod("PUT"); return request; })
            .header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("PROVIDED"));

    JsonNode result = pollExtraction(id, "GROOM_IDENTITY", token);
    assertThat(result.path("processingStatus").asText()).isEqualTo("OCR_FAILED");
    assertThat(result.path("fields").isMissingNode() || result.path("fields").isNull()).isTrue();
  }

  @Test
  void anotherCitizenCannotReadExtractionResults() throws Exception {
    String owner = login("9755500003");
    String id = createApplication(owner);

    mockMvc.perform(get("/api/applications/{id}/evidence/{type}/extraction", id, "BRIDE_IDENTITY")
            .header(HttpHeaders.AUTHORIZATION, login("9755500004")))
        .andExpect(status().isNotFound());
  }

  @Test
  void pdfUploadsAreNeverSentToExtraction() throws Exception {
    String token = login("9755500005");
    String id = createApplication(token);
    byte[] pdf = "%PDF-1.7 private".getBytes(StandardCharsets.US_ASCII);
    when(storage.put(any(), any(), any(), any(Long.class)))
        .thenReturn(new StoredDocument("private/marriage-evidence", "c".repeat(64), pdf.length));

    mockMvc.perform(multipart("/api/applications/{id}/documents/{type}", id, "MARRIAGE_EVIDENCE")
            .file(new MockMultipartFile("file", "evidence.pdf", "application/pdf", pdf))
            .param("expectedVersion", "0")
            .with(request -> { request.setMethod("PUT"); return request; })
            .header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.processingStatus").value("STORED"));

    org.mockito.Mockito.verifyNoInteractions(extractionService);
    assertThat(jdbc.queryForObject(
        "select count(*) from document_extraction_results where application_id = cast(? as uuid)",
        Integer.class, id)).isZero();
  }

  private JsonNode pollExtraction(String id, String type, String token) throws Exception {
    JsonNode last = null;
    for (int attempt = 0; attempt < 50; attempt++) {
      String body = mockMvc.perform(get("/api/applications/{id}/evidence/{type}/extraction", id, type)
              .header(HttpHeaders.AUTHORIZATION, token))
          .andExpect(status().isOk())
          .andReturn().getResponse().getContentAsString();
      last = objectMapper.readTree(body);
      String processingStatus = last.path("processingStatus").asText();
      if (!"OCR_PENDING".equals(processingStatus) && !"OCR_PROCESSING".equals(processingStatus)) {
        return last;
      }
      Thread.sleep(100);
    }
    return last;
  }

  private static byte[] jpegBytes() {
    return new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9};
  }

  private String createApplication(String authorization) throws Exception {
    String response = mockMvc.perform(post("/api/applications")
            .header(HttpHeaders.AUTHORIZATION, authorization)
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
