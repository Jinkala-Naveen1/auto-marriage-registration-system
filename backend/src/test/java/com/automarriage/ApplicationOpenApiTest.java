package com.automarriage;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ApplicationOpenApiTest extends PostgresIntegrationTest {
  @Autowired MockMvc mockMvc;

  @Test
  void openApiPublishesTypedDraftSchemas() throws Exception {
    mockMvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.components.schemas.ApplicationDraft").exists())
        .andExpect(jsonPath("$.components.schemas.PartyDraft.properties.legalName.maxLength").value(200))
        .andExpect(jsonPath("$.paths['/api/applications/{id}'].put.parameters[?(@.name=='If-Match')]").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{id}/submit'].post.parameters[?(@.name=='If-Match' && @.required==true)]").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{id}/submit'].post.parameters[?(@.name=='Idempotency-Key' && @.required==true)]").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{id}/submit'].post.responses['400'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.components.schemas.ApiError").exists())
        .andExpect(jsonPath("$.components.schemas.IdempotencyRecord").doesNotExist())
        .andExpect(jsonPath("$.components.schemas.ApplicationResponse.properties.retainedLegacy").doesNotExist());
  }
}
