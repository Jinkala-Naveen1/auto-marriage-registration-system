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
  void openApiPublishesTypedFrontendIntegrationSchemas() throws Exception {
    mockMvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.paths['/api/auth/otp-challenges'].post").exists())
        .andExpect(jsonPath("$.paths['/api/auth/otp-challenges/{challengeRef}/verify'].post").exists())
        .andExpect(jsonPath("$.paths['/api/auth/session'].get").exists())
        .andExpect(jsonPath("$.paths['/api/auth/logout'].post").exists())
        .andExpect(jsonPath("$.paths['/api/applications/mine'].get").exists())
        .andExpect(jsonPath("$.components.schemas.ApplicationDraft").exists())
        .andExpect(jsonPath("$.components.schemas.PartyDraft.properties.legalName.maxLength").value(200))
        .andExpect(jsonPath("$.paths['/api/applications/{id}'].put.parameters[?(@.name=='If-Match')]").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{id}/submit'].post.parameters[?(@.name=='If-Match' && @.required==true)]").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{id}/submit'].post.parameters[?(@.name=='Idempotency-Key' && @.required==true)]").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{id}/submit'].post.responses['400'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.components.schemas.ApiError").exists())
        .andExpect(jsonPath("$.components.schemas.ChallengeRequest").exists())
        .andExpect(jsonPath("$.components.schemas.ChallengeRequest.properties.clientType").exists())
        .andExpect(jsonPath("$.components.schemas.ChallengeRequest.properties.clientType.enum[?(@ == 'WEB')]").exists())
        .andExpect(jsonPath("$.components.schemas.ChallengeResponse").exists())
        .andExpect(jsonPath("$.components.schemas.VerifyRequest").exists())
        .andExpect(jsonPath("$.components.schemas.SessionResponse").exists())
        .andExpect(jsonPath("$.components.schemas.SessionResponse.properties.userId").exists())
        .andExpect(jsonPath("$.components.schemas.SessionResponse.properties.mobileNumber").exists())
        .andExpect(jsonPath("$.components.schemas.SessionResponse.properties.role").exists())
        .andExpect(jsonPath("$.components.schemas.SessionResponse.properties.clientType").exists())
        .andExpect(jsonPath("$.components.schemas.SessionResponse.properties.token").exists())
        .andExpect(jsonPath("$.components.schemas.ApplicationSummary").exists())
        .andExpect(jsonPath("$.components.schemas.ApplicationSummary.properties.id").exists())
        .andExpect(jsonPath("$.components.schemas.ApplicationSummary.properties.applicationNumber").exists())
        .andExpect(jsonPath("$.components.schemas.ApplicationSummary.properties.status").exists())
        .andExpect(jsonPath("$.components.schemas.ApplicationSummary.properties.brideName").exists())
        .andExpect(jsonPath("$.components.schemas.ApplicationSummary.properties.groomName").exists())
        .andExpect(jsonPath("$.components.schemas.ApplicationSummary.properties.updatedAt").exists())
        .andExpect(jsonPath("$.components.schemas.ApplicationSummary.properties.nextAction").exists())
        .andExpect(jsonPath("$.components.schemas.ApplicationSummary.required[?(@ == 'id')]").exists())
        .andExpect(jsonPath("$.components.schemas.ApplicationSummary.required[?(@ == 'applicationNumber')]").exists())
        .andExpect(jsonPath("$.components.schemas.ApplicationSummary.required[?(@ == 'updatedAt')]").exists())
        .andExpect(jsonPath("$.components.schemas.ApplicationSummary.required[?(@ == 'nextAction')]").exists())
        .andExpect(jsonPath("$.paths['/api/applications/mine'].get.responses['200'].content.*.schema.items['$ref']").value("#/components/schemas/ApplicationSummary"))
        .andExpect(jsonPath("$.paths['/api/auth/session'].get.security").exists())
        .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
        .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.description").exists())
        .andExpect(jsonPath("$.components.securitySchemes.sessionCookie.in").value("cookie"))
        .andExpect(jsonPath("$.components.securitySchemes.sessionCookie.name").value("AMRS_SESSION"))
        .andExpect(jsonPath("$.components.securitySchemes.sessionCookie.description").exists())
        .andExpect(jsonPath("$.paths['/api/auth/otp-challenges'].post.responses['400'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.paths['/api/auth/otp-challenges/{challengeRef}/verify'].post.responses['401'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.paths['/api/auth/logout'].post.security").exists())
        .andExpect(jsonPath("$.paths['/api/auth/logout'].post.parameters[?(@.name=='X-CSRF-Token' && @.in=='header')]").exists())
        .andExpect(jsonPath("$.paths['/api/auth/logout'].post.responses['403'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.paths['/api/applications'].post.security").exists())
        .andExpect(jsonPath("$.paths['/api/applications'].post.security[0].bearerAuth").exists())
        .andExpect(jsonPath("$.paths['/api/applications'].post.security[1].sessionCookie").exists())
        .andExpect(jsonPath("$.paths['/api/applications'].post.parameters[?(@.name=='X-CSRF-Token' && @.in=='header')]").exists())
        .andExpect(jsonPath("$.paths['/api/applications'].post.responses['401'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.paths['/api/applications'].post.responses['403'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.paths['/api/applications/{id}'].put.security").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{id}'].put.parameters[?(@.name=='X-CSRF-Token' && @.in=='header')]").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{id}/submit'].post.security").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{id}/submit'].post.parameters[?(@.name=='X-CSRF-Token' && @.in=='header')]").exists())
        .andExpect(jsonPath("$.paths['/api/registrar/applications/{id}/{action}'].post.security").exists())
        .andExpect(jsonPath("$.paths['/api/registrar/applications/{id}/{action}'].post.parameters[?(@.name=='X-CSRF-Token' && @.in=='header')]").exists())
        .andExpect(jsonPath("$.components.schemas.ApiError.properties.code").exists())
        .andExpect(jsonPath("$.components.schemas.ApiError.properties.message").exists())
        .andExpect(jsonPath("$.components.schemas.ApiError.properties.errors.type").value("array"))
        .andExpect(jsonPath("$.components.schemas.FieldError.properties.code").exists())
        .andExpect(jsonPath("$.components.schemas.FieldError.properties.field").exists())
        .andExpect(jsonPath("$.components.schemas.FieldError.properties.message").exists())
        .andExpect(jsonPath("$.paths['/api/auth/request-otp'].post.deprecated").value(true))
        .andExpect(jsonPath("$.paths['/api/auth/request-otp'].post.responses['200'].content.*.schema['$ref']").value("#/components/schemas/ChallengeResponse"))
        .andExpect(jsonPath("$.paths['/api/auth/request-otp'].post.responses['400'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.paths['/api/auth/request-otp'].post.responses['429'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.paths['/api/auth/verify-otp'].post.deprecated").value(true))
        .andExpect(jsonPath("$.paths['/api/auth/verify-otp'].post.responses['200'].content.*.schema['$ref']").value("#/components/schemas/SessionResponse"))
        .andExpect(jsonPath("$.paths['/api/auth/verify-otp'].post.responses['400'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.paths['/api/auth/verify-otp'].post.responses['401'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.paths['/api/auth/verify-otp'].post.responses['429'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.paths['/api/me'].get.deprecated").value(true))
        .andExpect(jsonPath("$.paths['/api/me'].get.security").exists())
        .andExpect(jsonPath("$.paths['/api/me'].get.responses['200'].content.*.schema['$ref']").value("#/components/schemas/SessionResponse"))
        .andExpect(jsonPath("$.paths['/api/me'].get.responses['400'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.paths['/api/me'].get.responses['401'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.components.schemas.AuthSession").doesNotExist())
        .andExpect(jsonPath("$.components.schemas.OtpChallenge").doesNotExist())
        .andExpect(jsonPath("$..credentialHash").doesNotExist())
        .andExpect(jsonPath("$..csrfHash").doesNotExist())
        .andExpect(jsonPath("$..otpHash").doesNotExist())
        .andExpect(jsonPath("$.components.schemas.IdempotencyRecord").doesNotExist())
        .andExpect(jsonPath("$.components.schemas.ApplicationResponse.properties.retainedLegacy").doesNotExist());
  }

  @Test
  void openApiPublishesPrivacySafeEvidenceWorkflowContract() throws Exception {
    mockMvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.paths['/api/applications/{applicationId}/evidence'].get").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{applicationId}/evidence/{type}'].put").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{applicationId}/declarations'].put").exists())
        .andExpect(jsonPath("$.paths['/api/registrar/applications/{applicationId}/evidence/{type}/review'].post").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{applicationId}/evidence/{type}'].put.security[0].bearerAuth").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{applicationId}/evidence/{type}'].put.security[1].sessionCookie").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{applicationId}/evidence/{type}'].put.parameters[?(@.name=='X-CSRF-Token')]").exists())
        .andExpect(jsonPath("$.components.schemas.ProvideEvidenceRequest.properties.originalFilename").exists())
        .andExpect(jsonPath("$.components.schemas.ProvideEvidenceRequest.properties.expectedVersion").exists())
        .andExpect(jsonPath("$.components.schemas.EvidenceResponse.properties.reference").exists())
        .andExpect(jsonPath("$.components.schemas.EvidenceResponse.properties.version").exists())
        .andExpect(jsonPath("$.components.schemas.EvidenceResponse.properties.createdAt").exists())
        .andExpect(jsonPath("$.components.schemas.EvidenceResponse.properties.type.enum.length()").value(6))
        .andExpect(jsonPath("$.components.schemas.EvidenceResponse.properties.status.enum.length()").value(3))
        .andExpect(jsonPath("$.paths['/api/applications/{applicationId}/evidence/{type}'].put.responses['409'].content.*.schema['$ref']").value("#/components/schemas/ApiError"))
        .andExpect(jsonPath("$.components.schemas..properties.content").doesNotExist())
        .andExpect(jsonPath("$.components.schemas..properties.base64").doesNotExist())
        .andExpect(jsonPath("$.components.schemas..properties.path").doesNotExist())
        .andExpect(jsonPath("$.components.schemas..properties.url").doesNotExist())
        .andExpect(jsonPath("$.components.schemas.ApplicationEvidence").doesNotExist())
        .andExpect(jsonPath("$.components.schemas.ApplicationDeclaration").doesNotExist());
  }

  @Test
  void openApiPublishesReviewedLocalOcrContract() throws Exception {
    mockMvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.paths['/api/applications/{applicationId}/ocr-extractions'].post").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{applicationId}/ocr-extractions/{extractionId}'].get").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{applicationId}/ocr-extractions/{extractionId}/confirm'].post").exists())
        .andExpect(jsonPath("$.paths['/api/applications/{applicationId}/ocr-extractions/{extractionId}/confirm'].post.parameters[?(@.name=='If-Match')]").exists())
        .andExpect(jsonPath("$.components.schemas.OcrExtractionResponse").exists())
        .andExpect(jsonPath("$.components.schemas.ConfirmOcrExtractionRequest").exists())
        .andExpect(jsonPath("$..localPath").doesNotExist());
  }
}
