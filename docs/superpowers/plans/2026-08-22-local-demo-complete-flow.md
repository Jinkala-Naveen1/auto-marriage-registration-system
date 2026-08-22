# Local Demo Complete Application Flow Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Deliver a fully local citizen-to-registrar workflow with status history, binary documents, OCR, correction/resubmission, registrar decisions, and downloadable demo certificates.

**Architecture:** Spring Boot remains the authorization and workflow boundary, PostgreSQL stores authoritative metadata, MinIO stores private binaries, and a local Tesseract HTTP adapter performs OCR. React consumes generated OpenAPI contracts for citizen, registrar, and public verification screens. Each slice is independently testable and builds on the preceding contract.

**Tech Stack:** Java 21, Spring Boot 3.5.3, PostgreSQL 17, Flyway, MinIO/S3 SDK, Apache PDFBox, ZXing, Tesseract, React 19, TypeScript, TanStack Query, React Hook Form, MUI, Vitest, Playwright, Docker Compose.

**Spec:** `docs/superpowers/specs/2026-08-22-local-demo-complete-flow-design.md`

## Global Constraints

- Everything runs locally through Docker Compose; no cloud dependency is permitted.
- Every certificate and public verification response says `DEMO — NOT LEGALLY VALID`.
- The browser never receives MinIO credentials, bucket names, object keys, filesystem paths, or OCR raw internals.
- JPG, PNG, and PDF are the only upload types; maximum size is configured, not client-selected.
- OCR suggestions never overwrite citizen data without explicit confirmation.
- Correction editing is limited to backend-authorized field paths and evidence types.
- All lifecycle and registrar mutations use optimistic versions and idempotency keys.
- English/Telugu, WCAG-oriented focus behavior, privacy-safe errors, and mobile citizen layouts are required.

---

### Task 1: Citizen Status Contract and Timeline

**Files:**
- Create: `backend/src/main/java/com/automarriage/status/CitizenTimelineItem.java`
- Create: `backend/src/main/java/com/automarriage/status/CitizenStatusResponse.java`
- Create: `backend/src/main/java/com/automarriage/status/ApplicationStatusController.java`
- Create: `backend/src/main/java/com/automarriage/status/ApplicationStatusService.java`
- Test: `backend/src/test/java/com/automarriage/status/ApplicationStatusApiTest.java`
- Modify: `frontend/src/api/applicationModels.ts`
- Modify: `frontend/src/api/backendServices.ts`
- Create: `frontend/src/features/applications/ApplicationStatusPage.tsx`
- Create: `frontend/src/features/applications/ApplicationStatusPage.test.tsx`
- Modify: `frontend/src/features/dashboard/DashboardPage.tsx`
- Modify: `frontend/src/app/App.tsx`
- Modify: `frontend/src/i18n/resources.ts`

**Interfaces:**
- Produces: `GET /api/applications/{id}/status -> CitizenStatusResponse` and `ApplicationService.getStatus(id, signal)`.
- Consumes: existing application ownership lookup and persisted `application_history`.

- [ ] **Step 1: Write failing backend privacy and ordering tests**

Assert an owner receives ascending public events and another citizen receives non-disclosing 404/403 behavior. Assert serialized JSON excludes actor IDs, raw reasons, payloads, object references, and exception text.

```java
mockMvc.perform(get("/api/applications/{id}/status", applicationId)
    .header("Authorization", citizenToken))
  .andExpect(status().isOk())
  .andExpect(jsonPath("$.applicationNumber").value("TS-MRG-2026-000001"))
  .andExpect(jsonPath("$.timeline[0].eventType").value("APPLICATION_CREATED"))
  .andExpect(jsonPath("$..actorId").doesNotExist());
```

- [ ] **Step 2: Run the backend test and verify RED**

Run: `.\mvnw.cmd -f pom.xml -Dtest=ApplicationStatusApiTest test`  
Expected: FAIL because the status endpoint does not exist.

- [ ] **Step 3: Implement the public status projection**

Define:

```java
public record CitizenTimelineItem(String eventType, Instant occurredAt, String actorCategory) {}
public record CitizenStatusResponse(UUID applicationId, String applicationNumber,
    String status, String nextAction, List<CitizenTimelineItem> timeline) {}
```

Map only closed lifecycle event names. Do not serialize stored free-text reasons through this endpoint.

- [ ] **Step 4: Add frontend adapter, route, timeline, and submission confirmation**

Add `getStatus`, route `/citizen/applications/:applicationId/status`, semantic ordered timeline, retry/session-expiry states, and dashboard links. After submit, navigate to status with `{ submitted: true }` and render a focused success alert containing the application number.

- [ ] **Step 5: Run focused frontend and backend tests**

Run: `.\mvnw.cmd -f pom.xml -Dtest=ApplicationStatusApiTest test`  
Run: `npm run test:run -- src/features/applications/ApplicationStatusPage.test.tsx src/features/dashboard/DashboardPage.test.tsx src/app/App.test.tsx`  
Expected: PASS.

- [ ] **Step 6: Commit**

```powershell
git add backend/src/main/java/com/automarriage/status backend/src/test/java/com/automarriage/status frontend/src
git commit -m "feat: add citizen application status timeline"
```

### Task 2: Private MinIO Document Storage and Upload API

**Files:**
- Modify: `backend/pom.xml`
- Create: `backend/src/main/resources/db/migration/V7__add_binary_document_metadata.sql`
- Create: `backend/src/main/java/com/automarriage/storage/DocumentStorage.java`
- Create: `backend/src/main/java/com/automarriage/storage/MinioDocumentStorage.java`
- Create: `backend/src/main/java/com/automarriage/storage/StoredDocument.java`
- Create: `backend/src/main/java/com/automarriage/storage/UploadPolicy.java`
- Create: `backend/src/main/java/com/automarriage/storage/DocumentController.java`
- Create: `backend/src/main/java/com/automarriage/storage/DocumentService.java`
- Modify: `backend/src/main/java/com/automarriage/evidence/ApplicationEvidence.java`
- Modify: `backend/src/main/java/com/automarriage/evidence/EvidenceRepository.java`
- Modify: `backend/src/main/java/com/automarriage/persistence/JdbcEvidenceRepository.java`
- Test: `backend/src/test/java/com/automarriage/storage/UploadPolicyTest.java`
- Test: `backend/src/test/java/com/automarriage/storage/DocumentApiTest.java`
- Test: `backend/src/test/java/com/automarriage/storage/MinioDocumentStorageIntegrationTest.java`
- Modify: `docker-compose.yml`

**Interfaces:**
- Produces: `PUT /api/applications/{id}/documents/{type}` multipart upload, authorized `GET` stream, and pre-submission `DELETE`.
- Produces: `DocumentStorage.put/open/delete`; later OCR and certificate tasks consume it.
- Consumes: existing evidence type/version rules and citizen ownership.

- [ ] **Step 1: Write upload-policy and ownership tests**

Test JPG/PNG/PDF magic bytes, 10 MiB default limit, normalized filename, extension/MIME mismatch, EICAR signature rejection, path-like filename rejection, owner isolation, stale evidence version, mutable-state checks, and private streaming headers.

```java
assertThatThrownBy(() -> policy.validate("id.pdf", "image/png", pngBytes))
    .isInstanceOf(DocumentPolicyException.class)
    .hasMessageContaining("DOCUMENT_MEDIA_TYPE_MISMATCH");
```

- [ ] **Step 2: Run storage tests and verify RED**

Run: `.\mvnw.cmd -f pom.xml -Dtest=UploadPolicyTest,DocumentApiTest,MinioDocumentStorageIntegrationTest test`  
Expected: FAIL because storage abstractions and migration are missing.

- [ ] **Step 3: Add migration and storage interfaces**

V7 adds `storage_reference`, `sha256`, `detected_media_type`, `size_bytes`, `processing_status`, and nullable OCR metadata linkage to `application_documents`. Keep storage references server-only in response mapping.

```java
public interface DocumentStorage {
  StoredDocument put(UUID applicationId, EvidenceType type, InputStream content, long size);
  InputStream open(String storageReference);
  void delete(String storageReference);
}
```

- [ ] **Step 4: Implement transactional compensation and streaming endpoints**

Stream multipart bytes to MinIO using generated keys. On database failure delete the new object; after successful replacement delete the old object. Downloads use `Content-Disposition: inline`, `nosniff`, private caching, and an application-controlled display filename.

- [ ] **Step 5: Add MinIO Compose service and configuration**

Use `minio/minio` with a private `auto-marriage-documents` bucket created by an init service. Backend receives local-only endpoint/access/secret environment values; no port exposure is required except an optional console bound to localhost.

- [ ] **Step 6: Run tests and commit**

Run: `.\mvnw.cmd -f pom.xml -Dtest=UploadPolicyTest,DocumentApiTest,MinioDocumentStorageIntegrationTest test`  
Run: `docker compose config --quiet`  
Expected: PASS.

```powershell
git add backend docker-compose.yml
git commit -m "feat: store private application documents in minio"
```

### Task 3: Durable Local OCR Pipeline

**Files:**
- Create: `backend/src/main/resources/db/migration/V8__add_ocr_jobs_and_results.sql`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrAdapter.java`
- Create: `backend/src/main/java/com/automarriage/ocr/TesseractOcrAdapter.java`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrJobRepository.java`
- Create: `backend/src/main/java/com/automarriage/ocr/JdbcOcrJobRepository.java`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrWorker.java`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrController.java`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrResultResponse.java`
- Test: `backend/src/test/java/com/automarriage/ocr/OcrWorkerTest.java`
- Test: `backend/src/test/java/com/automarriage/ocr/OcrApiTest.java`
- Test: `backend/src/test/java/com/automarriage/ocr/TesseractOcrSmokeTest.java`
- Create: `ocr/Dockerfile`
- Create: `ocr/app.py`
- Modify: `docker-compose.yml`

**Interfaces:**
- Produces: `OcrAdapter.extract(mediaType, bytes) -> OcrExtraction`, durable job states, and `GET /api/applications/{id}/documents/{type}/ocr`.
- Consumes: `DocumentStorage.open(storageReference)` and stored document checksum/version.

- [ ] **Step 1: Write deterministic state-transition tests**

Cover `PENDING -> PROCESSING -> OCR_COMPLETE`, bounded retry to `OCR_FAILED`, duplicate worker claims, document replacement invalidation, and ownership-safe response fields.

```java
when(adapter.extract("image/png", bytes)).thenReturn(
    new OcrExtraction("Anjali Sharma", List.of(new OcrSuggestion("legalName", "Anjali Sharma", 0.91))));
worker.processNext();
assertThat(repository.find(jobId).status()).isEqualTo(OcrStatus.OCR_COMPLETE);
```

- [ ] **Step 2: Run OCR tests and verify RED**

Run: `.\mvnw.cmd -f pom.xml -Dtest=OcrWorkerTest,OcrApiTest test`  
Expected: FAIL because OCR jobs do not exist.

- [ ] **Step 3: Implement durable jobs and deterministic test adapter**

Use `FOR UPDATE SKIP LOCKED` claim semantics, three attempts, explicit failure categories, and checksum-bound results. Store normalized text and closed field suggestions; never log OCR text.

- [ ] **Step 4: Implement local Tesseract service and adapter**

The OCR container accepts an internal multipart request and returns JSON. Render PDF pages locally before Tesseract. Reject public access; Compose exposes it only on the internal network.

- [ ] **Step 5: Run deterministic tests and real fixture smoke test**

Run: `.\mvnw.cmd -f pom.xml -Dtest=OcrWorkerTest,OcrApiTest test`  
Run: `.\mvnw.cmd -f pom.xml -Dtest=TesseractOcrSmokeTest -Docr.smoke.enabled=true test`  
Expected: PASS; smoke fixture contains a known name and date.

- [ ] **Step 6: Commit**

```powershell
git add backend ocr docker-compose.yml
git commit -m "feat: add durable local tesseract ocr"
```

### Task 4: Citizen Upload and OCR Suggestion UI

**Files:**
- Modify: `frontend/src/api/applicationModels.ts`
- Modify: `frontend/src/api/backendServices.ts`
- Modify: `frontend/src/features/applications/EvidenceChecklist.tsx`
- Modify: `frontend/src/features/applications/EvidenceChecklist.test.tsx`
- Create: `frontend/src/features/applications/OcrSuggestionPanel.tsx`
- Create: `frontend/src/features/applications/OcrSuggestionPanel.test.tsx`
- Modify: `frontend/src/features/applications/ApplicationReviewStep.tsx`
- Modify: `frontend/src/i18n/resources.ts`
- Modify: `frontend/src/test/accessibility.test.tsx`

**Interfaces:**
- Produces: upload/replace/delete/preview UI and explicit `onApplySuggestion(fieldPath, value)`.
- Consumes: Task 2 document endpoints and Task 3 OCR result endpoint.

- [ ] **Step 1: Write failing component and adapter tests**

Assert `<input type=file>` accept list, progress state, file-size precheck, retry/replace/delete, preview authorization, polling termination, OCR failure presentation, and explicit suggestion confirmation. Assert no base64, object key, path, or document contents enter localStorage/logging.

- [ ] **Step 2: Run frontend tests and verify RED**

Run: `npm run test:run -- src/features/applications/EvidenceChecklist.test.tsx src/features/applications/OcrSuggestionPanel.test.tsx src/api/applicationServices.test.ts`  
Expected: FAIL because binary service methods and UI are absent.

- [ ] **Step 3: Regenerate OpenAPI types and implement service methods**

Define stable methods:

```ts
uploadDocument(id: string, type: EvidenceType, file: File, expectedVersion: number, signal?: AbortSignal): Promise<DocumentItem>
deleteDocument(id: string, type: EvidenceType, expectedVersion: number, signal?: AbortSignal): Promise<void>
getOcrResult(id: string, type: EvidenceType, signal?: AbortSignal): Promise<OcrResult>
```

Use `FormData`; never set multipart `Content-Type` manually.

- [ ] **Step 4: Implement accessible upload and suggestion components**

Keep file objects only in component state until request completion. Poll OCR while pending with bounded intervals. Each suggestion shows extracted value/confidence and an explicit Apply button; application form values change only after Apply.

- [ ] **Step 5: Run tests, accessibility, typecheck, and commit**

Run: `npm run test:run -- src/features/applications src/api/applicationServices.test.ts src/test/accessibility.test.tsx`  
Run: `npm run typecheck`  
Expected: PASS.

```powershell
git add frontend/src frontend/src/api/generated
git commit -m "feat: upload documents and review ocr suggestions"
```

### Task 5: Structured Corrections and Citizen Resubmission

**Files:**
- Create: `backend/src/main/resources/db/migration/V9__add_structured_corrections.sql`
- Create: `backend/src/main/java/com/automarriage/correction/CorrectionItem.java`
- Create: `backend/src/main/java/com/automarriage/correction/CorrectionRequest.java`
- Create: `backend/src/main/java/com/automarriage/correction/CorrectionService.java`
- Create: `backend/src/main/java/com/automarriage/correction/CorrectionController.java`
- Create: `backend/src/main/java/com/automarriage/correction/JdbcCorrectionRepository.java`
- Modify: `backend/src/main/java/com/automarriage/draft/DraftValidationService.java`
- Modify: `backend/src/main/java/com/automarriage/submission/SubmissionReadinessService.java`
- Test: `backend/src/test/java/com/automarriage/correction/CorrectionApiTest.java`
- Test: `backend/src/test/java/com/automarriage/correction/CorrectionConcurrencyTest.java`
- Create: `frontend/src/features/corrections/CorrectionPage.tsx`
- Create: `frontend/src/features/corrections/CorrectionPage.test.tsx`
- Modify: `frontend/src/features/applications/ApplicationWizardPage.tsx`
- Modify: `frontend/src/app/App.tsx`
- Modify: `frontend/src/i18n/resources.ts`

**Interfaces:**
- Produces: registrar correction command, citizen correction query, resolution tracking, and scoped resubmission readiness.
- Consumes: application/evidence versions and the closed draft field grammar from the existing validation boundary.

- [ ] **Step 1: Write failing correction policy tests**

Test closed field/evidence paths, required public reason, atomic transition, stale version, repeated correction cycles, prohibited edits, resolved items, evidence replacement, declaration invalidation, and resubmission gate.

- [ ] **Step 2: Run tests and verify RED**

Run: `.\mvnw.cmd -f pom.xml -Dtest=CorrectionApiTest,CorrectionConcurrencyTest test`  
Expected: FAIL because structured corrections do not exist.

- [ ] **Step 3: Implement migration, repository, service, and endpoints**

Define registrar command:

```java
public record RequestCorrections(long expectedApplicationVersion,
    String idempotencyKey, List<CorrectionItemRequest> items) {}
public record CorrectionItemRequest(String targetType, String target, String reason) {}
```

Use `FIELD` and `EVIDENCE` target types. Only whitelisted targets persist. Draft update compares changed paths against unresolved allowed fields.

- [ ] **Step 4: Implement citizen correction page and scoped editing**

Route `/citizen/applications/:applicationId/corrections` displays exact items/reasons and links into permitted wizard fields or replacement upload controls. Non-authorized fields render read-only. Resubmit is enabled only after backend readiness succeeds.

- [ ] **Step 5: Run backend/frontend tests and commit**

Run: `.\mvnw.cmd -f pom.xml -Dtest=CorrectionApiTest,CorrectionConcurrencyTest,SubmissionApiTest test`  
Run: `npm run test:run -- src/features/corrections src/features/applications/ApplicationWizardPage.test.tsx`  
Expected: PASS.

```powershell
git add backend frontend/src
git commit -m "feat: add structured citizen correction workflow"
```

### Task 6: Registrar Queue, Review, Correction, and Approval UI

**Files:**
- Create: `backend/src/main/java/com/automarriage/registrar/RegistrarApplicationController.java`
- Create: `backend/src/main/java/com/automarriage/registrar/RegistrarApplicationService.java`
- Create: `backend/src/main/java/com/automarriage/registrar/RegistrarApplicationResponse.java`
- Test: `backend/src/test/java/com/automarriage/registrar/RegistrarApplicationApiTest.java`
- Modify: `frontend/src/api/services.ts`
- Modify: `frontend/src/api/backendServices.ts`
- Create: `frontend/src/features/registrar/RegistrarQueuePage.tsx`
- Create: `frontend/src/features/registrar/RegistrarQueuePage.test.tsx`
- Create: `frontend/src/features/registrar/RegistrarReviewPage.tsx`
- Create: `frontend/src/features/registrar/RegistrarReviewPage.test.tsx`
- Create: `frontend/src/features/registrar/DecisionDialog.tsx`
- Modify: `frontend/src/app/App.tsx`
- Modify: `frontend/src/i18n/resources.ts`
- Modify: `frontend/src/test/accessibility.test.tsx`

**Interfaces:**
- Produces: paged registrar queue/detail responses and versioned correction/approval actions.
- Consumes: document preview, OCR results, evidence review, Task 5 corrections, and existing role/session enforcement.

- [ ] **Step 1: Write failing registrar authorization and response tests**

Assert registrar-only access, stable pagination/filtering, privacy-limited queue rows, complete review detail, evidence acceptance, readiness-gated approval, correction confirmation, stale conflicts, and idempotent decisions.

- [ ] **Step 2: Run backend tests and verify RED**

Run: `.\mvnw.cmd -f pom.xml -Dtest=RegistrarApplicationApiTest test`  
Expected: FAIL because typed registrar APIs do not exist.

- [ ] **Step 3: Implement typed registrar APIs**

Replace the dynamic `/{action}` surface for frontend use with explicit endpoints:

```text
GET  /api/registrar/applications?status=&page=&size=
GET  /api/registrar/applications/{id}
POST /api/registrar/applications/{id}/corrections
POST /api/registrar/applications/{id}/approve
```

Keep compatibility only where existing tests require it; new UI uses typed endpoints.

- [ ] **Step 4: Implement registrar routes and decision confirmations**

Queue route supports status filter and pagination. Review route groups citizen values, authorized document preview, OCR suggestions/confidence, evidence review, and history. Correction and approval use accessible confirmation dialogs and remain disabled while pending.

- [ ] **Step 5: Run focused tests and commit**

Run: `.\mvnw.cmd -f pom.xml -Dtest=RegistrarApplicationApiTest,RegistrarEvidenceApiTest test`  
Run: `npm run test:run -- src/features/registrar src/test/accessibility.test.tsx`  
Run: `npm run typecheck`  
Expected: PASS.

```powershell
git add backend frontend/src
git commit -m "feat: add local registrar review workflow"
```

### Task 7: Watermarked PDF Certificate and Public Verification

**Files:**
- Modify: `backend/pom.xml`
- Create: `backend/src/main/resources/db/migration/V10__add_certificate_artifacts.sql`
- Create: `backend/src/main/java/com/automarriage/certificate/CertificateGenerator.java`
- Create: `backend/src/main/java/com/automarriage/certificate/PdfCertificateGenerator.java`
- Create: `backend/src/main/java/com/automarriage/certificate/CertificateService.java`
- Create: `backend/src/main/java/com/automarriage/certificate/CertificateController.java`
- Test: `backend/src/test/java/com/automarriage/certificate/CertificateGenerationTest.java`
- Test: `backend/src/test/java/com/automarriage/certificate/CertificateApiTest.java`
- Create: `frontend/src/features/certificates/CitizenCertificatePage.tsx`
- Create: `frontend/src/features/certificates/CitizenCertificatePage.test.tsx`
- Create: `frontend/src/features/certificates/PublicVerificationPage.tsx`
- Create: `frontend/src/features/certificates/PublicVerificationPage.test.tsx`
- Modify: `frontend/src/app/App.tsx`
- Modify: `frontend/src/i18n/resources.ts`

**Interfaces:**
- Produces: idempotent certificate generation, owner-only PDF stream, and minimal public verification.
- Consumes: approved canonical application snapshot and `DocumentStorage` for private PDF persistence.

- [ ] **Step 1: Write failing PDF and privacy tests**

Assert generated PDF text includes application/certificate details and repeated demo watermark, QR contains only the verification URL, regeneration is idempotent, download is owner-only, and public response excludes PII/document/OCR/storage fields.

```java
String text = new PDFTextStripper().getText(Loader.loadPDF(pdfBytes));
assertThat(text).contains("DEMO — NOT LEGALLY VALID", "TS-MRG-2026-000001");
```

- [ ] **Step 2: Run certificate tests and verify RED**

Run: `.\mvnw.cmd -f pom.xml -Dtest=CertificateGenerationTest,CertificateApiTest test`  
Expected: FAIL because PDF artifacts are absent.

- [ ] **Step 3: Add PDFBox/ZXing and implement generation**

Generate from the immutable approved snapshot, store PDF checksum/reference/status, and expose `GENERATION_PENDING`, `AVAILABLE`, or `GENERATION_FAILED`. Retry uses the same application/version key and cannot create a second certificate.

- [ ] **Step 4: Implement citizen and public pages**

Citizen page shows status, number, demo disclaimer, and authenticated download. Public route `/verify-certificate/:verificationCode` shows valid/not-found state and only approved public metadata.

- [ ] **Step 5: Run tests and commit**

Run: `.\mvnw.cmd -f pom.xml -Dtest=CertificateGenerationTest,CertificateApiTest test`  
Run: `npm run test:run -- src/features/certificates src/app/App.test.tsx`  
Expected: PASS.

```powershell
git add backend frontend/src
git commit -m "feat: generate and verify local demo certificates"
```

### Task 8: Compose Orchestration, Live Journeys, and Documentation

**Files:**
- Modify: `docker-compose.yml`
- Create: `frontend/Dockerfile`
- Modify: `frontend/playwright.integration.config.ts`
- Create: `frontend/e2e/live-approval-certificate.spec.ts`
- Create: `frontend/e2e/live-correction-cycle.spec.ts`
- Create: `frontend/e2e/live-recovery.spec.ts`
- Modify: `frontend/e2e/mockBackend.ts`
- Modify: `scripts/smoke-test.ps1`
- Modify: `README.md`
- Modify: `frontend/README.md`
- Modify: `docs/context.md`
- Modify: `docs/implementation/gaps.md`

**Interfaces:**
- Produces: one-command local stack and three complete live browser journeys.
- Consumes: all Tasks 1–7 APIs and screens.

- [ ] **Step 1: Write failing live Playwright journeys**

Use fixture documents under `frontend/e2e/fixtures/`. Prove:

```text
citizen login -> draft -> upload -> OCR -> submit -> registrar login -> approve
-> citizen certificate download -> public verification
```

and:

```text
submit -> registrar correction -> citizen scoped edit/replacement -> resubmit
-> registrar approve -> timeline contains both cycles
```

Recovery test injects one upload failure, one OCR failure result, and one stale version, then completes using visible recovery actions.

- [ ] **Step 2: Run journeys and verify RED**

Run: `npm run e2e:integration -- --reporter=line`  
Expected: new journeys fail until complete orchestration and seed roles exist.

- [ ] **Step 3: Complete Compose and local seed behavior**

Expose frontend on localhost, backend on localhost, keep PostgreSQL/MinIO/OCR internal, add health checks, dependency conditions, named volumes, local registrar seed credentials, and deterministic reset instructions. Never use production-like secret names without `local-demo-only` values.

- [ ] **Step 4: Run complete verification**

Run from repository root:

```powershell
docker compose config --quiet
.\backend\mvnw.cmd -f backend\pom.xml test
npm --prefix frontend run api:check
npm --prefix frontend run verify
npm --prefix frontend run e2e:integration -- --reporter=line
powershell -File scripts/smoke-test.ps1
git diff --check
```

Expected: all commands exit `0`; backend reports zero failures/errors, frontend unit/browser suites pass, live correction and approval/certificate journeys pass, the downloaded PDF contains the demo watermark, and public verification exposes no private fields.

- [ ] **Step 5: Synchronize documentation and gaps**

Document local startup, MinIO/Tesseract health, demo citizen/registrar login, reset/cleanup, fixture limitations, and security boundaries. Resolve only status/correction/local-upload/local-OCR/demo-certificate gaps; keep production identity, government integration, digital signing, and legal issuance open.

- [ ] **Step 6: Request final review and commit**

```powershell
git add docker-compose.yml frontend scripts README.md docs
git commit -m "test: verify complete local application flow"
```

Final review must report no Critical or Important findings before push and merge.

