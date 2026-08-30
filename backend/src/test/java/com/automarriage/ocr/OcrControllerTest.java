package com.automarriage.ocr;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.automarriage.auth.AuthenticatedPrincipal;
import com.automarriage.auth.AuthenticationResolver;
import com.automarriage.auth.ClientType;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class OcrControllerTest {
  private final UUID applicationId = UUID.fromString("10000000-0000-0000-0000-000000000001");
  private final UUID extractionId = UUID.fromString("20000000-0000-0000-0000-000000000001");
  private final AuthenticatedPrincipal principal = new AuthenticatedPrincipal(UUID.randomUUID(),
      "9876543210", "CITIZEN", UUID.randomUUID(), ClientType.MOBILE);
  private AuthenticationResolver authentication;
  private OcrExtractionService service;
  private MockMvc mvc;

  @BeforeEach void setUp() {
    authentication = mock(AuthenticationResolver.class);
    service = mock(OcrExtractionService.class);
    when(authentication.resolve(any())).thenReturn(principal);
    when(service.extract(any(), eq(applicationId), eq(OcrDocumentKind.BRIDE_IDENTITY), isNull(), any()))
        .thenReturn(response());
    when(service.get(any(), eq(applicationId), eq(extractionId))).thenReturn(response());
    mvc = MockMvcBuilders.standaloneSetup(new OcrController(service, authentication)).build();
  }

  @Test void acceptsMultipartExtractionWithoutExposingLocalPath() throws Exception {
    mvc.perform(multipart("/api/applications/{applicationId}/ocr-extractions", applicationId)
        .file(new MockMultipartFile("file", "bride.png", "image/png", "bytes".getBytes()))
        .param("documentKind", "BRIDE_IDENTITY"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.fields.name.value").value("ABC"))
        .andExpect(jsonPath("$.documentReference").value("opaque-reference-1234567890abcdef"))
        .andExpect(jsonPath("$.localPath").doesNotExist());
  }

  @Test void returnsOwnedPersistedExtraction() throws Exception {
    mvc.perform(get("/api/applications/{applicationId}/ocr-extractions/{extractionId}",
            applicationId, extractionId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(extractionId.toString()));
  }

  private OcrExtractionResponse response() {
    return new OcrExtractionResponse(extractionId, applicationId, OcrDocumentKind.BRIDE_IDENTITY,
        null, "bride.png", "opaque-reference-1234567890abcdef", "Name: ABC",
        Map.of("name", ExtractedField.recognized("ABC", "ABC", 98)), List.of(),
        OcrExtractionStatus.COMPLETED, Instant.parse("2026-08-30T00:00:00Z"));
  }
}
