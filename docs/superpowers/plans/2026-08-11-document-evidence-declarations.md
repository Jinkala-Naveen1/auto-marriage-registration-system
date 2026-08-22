# Document Evidence and Declarations Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a durable demo evidence checklist, citizen declarations, registrar evidence review, correction/resubmission gates, and approval-to-certificate workflow without storing binary files.

**Architecture:** A focused `evidence` package owns closed evidence/declaration policy and application services. JDBC adapters persist normalized metadata through a forward-only Flyway migration, existing authentication supplies trusted principals, submission composes evidence readiness with typed-draft readiness, and registrar decisions recheck evidence inside their transactions.

**Tech Stack:** Java 21, Spring Boot, Spring JDBC, PostgreSQL 17, Flyway, Jakarta Validation, springdoc OpenAPI, JUnit 5, AssertJ, MockMvc, Testcontainers, Maven Wrapper, Docker Compose.

## Global Constraints

- This is workflow simulation only: never accept or store binary files, filesystem paths, URLs, base64 content, or caller-selected storage keys.
- Required evidence types are exactly `BRIDE_IDENTITY`, `GROOM_IDENTITY`, `BRIDE_AGE_PROOF`, `GROOM_AGE_PROOF`, `ADDRESS_PROOF`, and `MARRIAGE_EVIDENCE`.
- Required declaration types are exactly `INFORMATION_ACCURATE` and `BOTH_PARTIES_CONSENT`.
- Evidence statuses are exactly `PROVIDED`, `ACCEPTED`, and `CORRECTION_REQUIRED`.
- Citizen evidence/declaration mutation is allowed only in `DRAFT` or `CORRECTION_REQUESTED`; registrar evidence review is allowed only in `SUBMITTED`.
- Submission requires all six evidence rows and both declarations; approval requires all six evidence rows to be `ACCEPTED`.
- Entering `CORRECTION_REQUESTED` invalidates both declarations; resubmission requires explicit reconfirmation.
- All citizen and registrar evidence writes use optimistic versions. Creation expects version `0`; stale writes return `STALE_EVIDENCE_VERSION` without overwriting data.
- The backend generates opaque demo references with secure randomness. Raw document content and legal identity data are never added by this capability.
- Keep previous Flyway migrations byte-identical; create only a new forward migration.
- Existing cookie/bearer authentication, CSRF enforcement, stable error envelope, and application lifecycle remain authoritative.
- Do not commit `.idea` files or unrelated workspace changes.

---

## File Structure

- `com.automarriage.evidence`: closed enums, immutable records, policy, service, requests, and evidence-specific exceptions.
- `com.automarriage.evidence.EvidenceRepository` and `DeclarationRepository`: persistence ports used by services.
- `com.automarriage.persistence.JdbcEvidenceRepository` and `JdbcDeclarationRepository`: PostgreSQL adapters only.
- `com.automarriage.evidence.EvidenceController`: citizen and registrar HTTP endpoints; existing `ApiController` keeps application decisions.
- `SubmissionService`: composes existing typed-draft readiness with evidence/declaration readiness.
- `Store.decide`: composes evidence correction/approval gates with existing lifecycle and certificate transaction.

### Task 1: Closed Evidence Domain and Validation Policy

**Files:**
- Create: `backend/src/main/java/com/automarriage/evidence/EvidenceType.java`
- Create: `backend/src/main/java/com/automarriage/evidence/EvidenceStatus.java`
- Create: `backend/src/main/java/com/automarriage/evidence/DeclarationType.java`
- Create: `backend/src/main/java/com/automarriage/evidence/ApplicationEvidence.java`
- Create: `backend/src/main/java/com/automarriage/evidence/ApplicationDeclaration.java`
- Create: `backend/src/main/java/com/automarriage/evidence/EvidencePolicy.java`
- Create: `backend/src/main/java/com/automarriage/evidence/EvidenceException.java`
- Create: `backend/src/main/java/com/automarriage/evidence/StaleEvidenceVersionException.java`
- Create: `backend/src/main/java/com/automarriage/evidence/ApplicationStateConflictException.java`
- Test: `backend/src/test/java/com/automarriage/evidence/EvidencePolicyTest.java`

**Interfaces:**
- Produces: `EvidenceType.required(): Set<EvidenceType>` containing all six types.
- Produces: `DeclarationType.required(): Set<DeclarationType>` containing both types.
- Produces: `EvidencePolicy.safeFilename(String): String`.
- Produces: `EvidencePolicy.requireComplete(Set<EvidenceType>, Set<DeclarationType>): void`.
- Produces: `EvidencePolicy.requireApprovalReady(Collection<ApplicationEvidence>): void`.
- Produces: `EvidenceException(String code, String message)` with `code()`.

- [ ] **Step 1: Write failing policy tests**

```java
@Test void policyUsesTheClosedDemoChecklist() {
  assertThat(EvidenceType.required()).containsExactlyInAnyOrder(
      BRIDE_IDENTITY, GROOM_IDENTITY, BRIDE_AGE_PROOF,
      GROOM_AGE_PROOF, ADDRESS_PROOF, MARRIAGE_EVIDENCE);
  assertThat(DeclarationType.required()).containsExactlyInAnyOrder(
      INFORMATION_ACCURATE, BOTH_PARTIES_CONSENT);
}

@Test void filenameRejectsPathsUrlsAndUnsupportedCharacters() {
  assertThatThrownBy(() -> policy.safeFilename("../passport.pdf"))
      .isInstanceOf(EvidenceException.class)
      .extracting("code").isEqualTo("EVIDENCE_METADATA_INVALID");
  assertThatThrownBy(() -> policy.safeFilename("https://files.example/id.pdf"))
      .isInstanceOf(EvidenceException.class);
  assertThat(policy.safeFilename("Bride-ID 2026.pdf")).isEqualTo("Bride-ID 2026.pdf");
}

@Test void approvalRequiresEveryEvidenceItemAccepted() {
  var evidence = completeEvidence(PROVIDED);
  assertThatThrownBy(() -> policy.requireApprovalReady(evidence))
      .extracting("code").isEqualTo("EVIDENCE_REVIEW_INCOMPLETE");
}
```

- [ ] **Step 2: Run RED**

Run: `\.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=EvidencePolicyTest' test`

Expected: compilation fails because the evidence domain does not exist.

- [ ] **Step 3: Implement minimal immutable domain and policy**

Use records with nonnull constructor checks. `ApplicationEvidence` fields are `UUID id`, `UUID applicationId`, `EvidenceType type`, `String originalFilename`, `String reference`, `EvidenceStatus status`, `String registrarNote`, `long version`, `Instant createdAt`, and `Instant updatedAt`. `ApplicationDeclaration` fields are `UUID applicationId`, `DeclarationType type`, `UUID acceptedBy`, `Instant acceptedAt`, and `long version`.

`safeFilename` trims input, requires 1–120 characters, rejects `/`, `\\`, `:`, control characters, URLs, and names outside `[A-Za-z0-9][A-Za-z0-9._() -]{0,119}`. Policy failures use the stable codes from the design.
`StaleEvidenceVersionException` extends `EvidenceException` with code
`STALE_EVIDENCE_VERSION`; `ApplicationStateConflictException` uses
`APPLICATION_STATE_CONFLICT`.

- [ ] **Step 4: Run GREEN and boundary cases**

Run: `\.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=EvidencePolicyTest' test`

Expected: all policy tests pass, including blank/overlong filename, incomplete submission, and incomplete approval cases.

- [ ] **Step 5: Commit**

```powershell
git add backend/src/main/java/com/automarriage/evidence backend/src/test/java/com/automarriage/evidence/EvidencePolicyTest.java
git commit -m "feat: define document evidence policy"
```

### Task 2: Flyway Schema and PostgreSQL Repository Adapters

**Files:**
- Create: `backend/src/main/resources/db/migration/V6__add_application_evidence_and_declarations.sql`
- Create: `backend/src/main/java/com/automarriage/evidence/EvidenceRepository.java`
- Create: `backend/src/main/java/com/automarriage/evidence/DeclarationRepository.java`
- Create: `backend/src/main/java/com/automarriage/persistence/JdbcEvidenceRepository.java`
- Create: `backend/src/main/java/com/automarriage/persistence/JdbcDeclarationRepository.java`
- Modify: `backend/src/test/java/com/automarriage/PostgresIntegrationTest.java`
- Test: `backend/src/test/java/com/automarriage/evidence/JdbcEvidenceRepositoryTest.java`
- Test: `backend/src/test/java/com/automarriage/evidence/JdbcDeclarationRepositoryTest.java`
- Test: `backend/src/test/java/com/automarriage/PostgresIntegrationTestSmokeTest.java`

**Interfaces:**
- Produces: `EvidenceRepository.findAll(UUID applicationId): List<ApplicationEvidence>`.
- Produces: `EvidenceRepository.provide(UUID applicationId, EvidenceType type, String filename, String reference, long expectedVersion, Instant now): ApplicationEvidence`.
- Produces: `EvidenceRepository.review(UUID applicationId, EvidenceType type, EvidenceStatus target, String note, long expectedVersion, Instant now): ApplicationEvidence`.
- Produces: `DeclarationRepository.findAll(UUID applicationId): List<ApplicationDeclaration>`.
- Produces: `DeclarationRepository.acceptAll(UUID applicationId, UUID citizenId, Set<DeclarationType> types, Instant now): List<ApplicationDeclaration>`.
- Produces: `DeclarationRepository.invalidateAll(UUID applicationId): int`.

- [ ] **Step 1: Write failing migration/repository tests**

```java
@Test void citizenProvidesAndReplacesEvidenceWithOptimisticVersion() {
  var created = repository.provide(applicationId, BRIDE_IDENTITY,
      "bride-id.pdf", "demo-ref-1", 0, NOW);
  assertThat(created.version()).isEqualTo(1);
  assertThat(created.status()).isEqualTo(PROVIDED);

  var replaced = repository.provide(applicationId, BRIDE_IDENTITY,
      "bride-id-new.pdf", "demo-ref-2", 1, NOW.plusSeconds(1));
  assertThat(replaced.version()).isEqualTo(2);
  assertThatThrownBy(() -> repository.provide(applicationId, BRIDE_IDENTITY,
      "stale.pdf", "demo-ref-3", 1, NOW.plusSeconds(2)))
      .isInstanceOf(StaleEvidenceVersionException.class);
}

@Test void declarationsCanBeAcceptedAndInvalidated() {
  assertThat(repository.acceptAll(applicationId, citizenId,
      DeclarationType.required(), NOW)).hasSize(2);
  assertThat(repository.invalidateAll(applicationId)).isEqualTo(2);
  assertThat(repository.findAll(applicationId)).isEmpty();
}
```

Also assert check constraints, unique `(application_id, evidence_type)`, cascade deletion, V1→V6 upgrade compatibility, state-gated citizen/reviewer writes, and indexed columns through PostgreSQL metadata.

- [ ] **Step 2: Run RED**

Run: `\.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=JdbcEvidenceRepositoryTest,JdbcDeclarationRepositoryTest,PostgresIntegrationTestSmokeTest' test`

Expected: compilation/migration failure because V6 and adapters are absent.

- [ ] **Step 3: Add V6 and repository ports/adapters**

V6 creates `application_documents` and `application_declarations` with the exact constraints from the design. Do not edit V1–V5. `provide` uses `INSERT ... SELECT` for expected version `0` and a conditional `UPDATE` for replacement; both require the application status to be `DRAFT` or `CORRECTION_REQUESTED`. `review` accepts only `ACCEPTED` or `CORRECTION_REQUIRED` and requires the application to remain `SUBMITTED`. Map zero-row mutations to a typed stale/state exception after a read-only classification query.
`acceptAll` locks or conditionally reads the application in the same transaction and persists both
rows only while the application remains `DRAFT` or `CORRECTION_REQUESTED`.

- [ ] **Step 4: Run GREEN**

Run: `\.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=JdbcEvidenceRepositoryTest,JdbcDeclarationRepositoryTest,PostgresIntegrationTestSmokeTest' test`

Expected: repository and Flyway upgrade tests pass against PostgreSQL 17.

- [ ] **Step 5: Commit**

```powershell
git add backend/src/main/resources/db/migration/V6__add_application_evidence_and_declarations.sql backend/src/main/java/com/automarriage/evidence backend/src/main/java/com/automarriage/persistence/JdbcEvidenceRepository.java backend/src/main/java/com/automarriage/persistence/JdbcDeclarationRepository.java backend/src/test/java/com/automarriage
git commit -m "feat: persist application evidence metadata"
```

### Task 3: Citizen Evidence Service and API

**Files:**
- Create: `backend/src/main/java/com/automarriage/evidence/EvidenceService.java`
- Create: `backend/src/main/java/com/automarriage/evidence/EvidenceController.java`
- Create: `backend/src/main/java/com/automarriage/evidence/EvidenceResponse.java`
- Create: `backend/src/main/java/com/automarriage/evidence/ProvideEvidenceRequest.java`
- Create: `backend/src/main/java/com/automarriage/evidence/SecureEvidenceReferenceGenerator.java`
- Modify: `backend/src/main/java/com/automarriage/api/ApiExceptionHandler.java`
- Test: `backend/src/test/java/com/automarriage/evidence/EvidenceServiceTest.java`
- Test: `backend/src/test/java/com/automarriage/evidence/EvidenceApiTest.java`

**Interfaces:**
- Produces: `EvidenceService.list(AuthenticatedPrincipal, UUID): List<EvidenceResponse>`.
- Produces: `EvidenceService.provide(AuthenticatedPrincipal, UUID, EvidenceType, ProvideEvidenceRequest): EvidenceResponse`.
- Consumes: `ProvideEvidenceRequest(String originalFilename, long expectedVersion)`.
- Produces: backend-generated 32-byte base64url no-padding evidence references.

- [ ] **Step 1: Write failing ownership/API tests**

```java
@Test void citizenCanProvideMetadataButCannotSupplyAReferenceOrFileContent() throws Exception {
  mockMvc.perform(put("/api/applications/{id}/evidence/BRIDE_IDENTITY", applicationId)
          .header(AUTHORIZATION, bearer(citizenToken))
          .contentType(APPLICATION_JSON)
          .content("{\"originalFilename\":\"bride-id.pdf\",\"expectedVersion\":0}"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.reference").isNotEmpty())
      .andExpect(jsonPath("$.status").value("PROVIDED"));

  mockMvc.perform(put("/api/applications/{id}/evidence/GROOM_IDENTITY", applicationId)
          .header(AUTHORIZATION, bearer(citizenToken))
          .contentType(APPLICATION_JSON)
          .content("{\"originalFilename\":\"id.pdf\",\"expectedVersion\":0,\"url\":\"https://x\"}"))
      .andExpect(status().isBadRequest());
}
```

Add tests for another citizen receiving the existing non-disclosing ownership response, registrar mutation rejection, invalid enum/filename, DRAFT and CORRECTION_REQUESTED success, SUBMITTED rejection, stale version, cookie+CSRF success, and bearer success.

- [ ] **Step 2: Run RED**

Run: `\.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=EvidenceServiceTest,EvidenceApiTest' test`

Expected: endpoints/services are absent.

- [ ] **Step 3: Implement service/controller/error mapping**

Resolve the application through `ApplicationRepository`, enforce citizen role and ownership before returning evidence, validate state, filename, and type, generate the opaque reference inside the backend, then invoke the repository. Map evidence errors through the existing `ApiError` envelope: invalid input `400`, authentication `401`, authorization/CSRF `403`, missing application `404`, and stale/state conflict `409`.

- [ ] **Step 4: Run GREEN**

Run: `\.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=EvidenceServiceTest,EvidenceApiTest' test`

Expected: all citizen evidence behaviors pass.

- [ ] **Step 5: Commit**

```powershell
git add backend/src/main/java/com/automarriage/evidence backend/src/main/java/com/automarriage/api/ApiExceptionHandler.java backend/src/test/java/com/automarriage/evidence
git commit -m "feat: expose citizen evidence metadata"
```

### Task 4: Declarations and Submission Readiness

**Files:**
- Create: `backend/src/main/java/com/automarriage/evidence/DeclarationService.java`
- Create: `backend/src/main/java/com/automarriage/evidence/DeclarationResponse.java`
- Create: `backend/src/main/java/com/automarriage/evidence/AcceptDeclarationsRequest.java`
- Modify: `backend/src/main/java/com/automarriage/evidence/EvidenceController.java`
- Modify: `backend/src/main/java/com/automarriage/submission/SubmissionService.java`
- Modify: `backend/src/main/java/com/automarriage/submission/SubmissionReadinessService.java`
- Test: `backend/src/test/java/com/automarriage/evidence/DeclarationServiceTest.java`
- Test: `backend/src/test/java/com/automarriage/evidence/DeclarationApiTest.java`
- Modify: `backend/src/test/java/com/automarriage/submission/SubmissionReadinessServiceTest.java`
- Modify: `backend/src/test/java/com/automarriage/submission/SubmissionServiceTest.java`

**Interfaces:**
- Produces: `DeclarationService.acceptAll(AuthenticatedPrincipal, UUID, AcceptDeclarationsRequest): List<DeclarationResponse>`.
- Consumes: `AcceptDeclarationsRequest(Set<DeclarationType> acceptedDeclarations)`; the set must equal `DeclarationType.required()`.
- Produces: `SubmissionReadinessService.requireReady(ApplicationDraft, Collection<ApplicationEvidence>, Collection<ApplicationDeclaration>): void`.

- [ ] **Step 1: Write failing declaration/readiness tests**

```java
@Test void partialDeclarationsAreRejected() {
  var request = new AcceptDeclarationsRequest(Set.of(INFORMATION_ACCURATE));
  assertThatThrownBy(() -> service.acceptAll(citizen, applicationId, request))
      .extracting("code").isEqualTo("DECLARATION_REQUIRED");
}

@Test void submissionRequiresEvidenceAndDeclarations() {
  assertThatThrownBy(() -> readiness.requireReady(validDraft(), List.of(), List.of()))
      .isInstanceOf(SubmissionNotReadyException.class)
      .satisfies(error -> assertThat(((SubmissionNotReadyException) error).violations())
          .extracting("code").contains("EVIDENCE_REQUIRED", "DECLARATION_REQUIRED"));
}
```

Verify the readiness response identifies missing evidence/declaration types deterministically and never requires registrar acceptance at submission time.

- [ ] **Step 2: Run RED**

Run: `\.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=DeclarationServiceTest,DeclarationApiTest,SubmissionReadinessServiceTest,SubmissionServiceTest' test`

Expected: declaration endpoint and evidence-aware readiness are absent.

- [ ] **Step 3: Implement declaration acceptance and readiness composition**

Add `PUT /api/applications/{id}/declarations`. Enforce citizen ownership/state and exact complete set. Load evidence/declarations inside `SubmissionService` immediately before its lifecycle/CAS transition and pass them to readiness. Preserve idempotency: a replay of an already successful submission returns the stored response without re-evaluating a now-changed request body.

- [ ] **Step 4: Run GREEN**

Run: `\.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=DeclarationServiceTest,DeclarationApiTest,SubmissionReadinessServiceTest,SubmissionServiceTest' test`

Expected: declaration and submission gate tests pass.

- [ ] **Step 5: Commit**

```powershell
git add backend/src/main/java/com/automarriage/evidence backend/src/main/java/com/automarriage/submission backend/src/test/java/com/automarriage/evidence backend/src/test/java/com/automarriage/submission
git commit -m "feat: require evidence declarations for submission"
```

### Task 5: Registrar Review, Correction, and Approval Gates

**Files:**
- Create: `backend/src/main/java/com/automarriage/evidence/ReviewEvidenceRequest.java`
- Modify: `backend/src/main/java/com/automarriage/evidence/EvidenceService.java`
- Modify: `backend/src/main/java/com/automarriage/evidence/EvidenceController.java`
- Modify: `backend/src/main/java/com/automarriage/Store.java`
- Modify: `backend/src/main/java/com/automarriage/api/ApiExceptionHandler.java`
- Test: `backend/src/test/java/com/automarriage/evidence/RegistrarEvidenceServiceTest.java`
- Test: `backend/src/test/java/com/automarriage/evidence/RegistrarEvidenceApiTest.java`
- Modify: `backend/src/test/java/com/automarriage/persistence/JdbcCertificateRepositoryTest.java`
- Modify: `backend/src/test/java/com/automarriage/lifecycle/ApplicationLifecycleTest.java`

**Interfaces:**
- Produces: `EvidenceService.review(AuthenticatedPrincipal, UUID, EvidenceType, ReviewEvidenceRequest): EvidenceResponse`.
- Consumes: `ReviewEvidenceRequest(EvidenceStatus status, String note, long expectedVersion)`; only `ACCEPTED` and `CORRECTION_REQUIRED` are legal targets.
- Produces: `EvidenceService.requireCorrectionReady(UUID): void`, requiring at least one correction item with note.
- Produces: `EvidenceService.requireApprovalReady(UUID): void`, requiring all six accepted.
- Produces: `DeclarationService.invalidateAll(UUID): void` for use inside correction transaction.

- [ ] **Step 1: Write failing registrar decision tests**

```java
@Test void correctionReviewRequiresANote() {
  var request = new ReviewEvidenceRequest(CORRECTION_REQUIRED, " ", 1);
  assertThatThrownBy(() -> service.review(registrar, applicationId, BRIDE_IDENTITY, request))
      .extracting("code").isEqualTo("EVIDENCE_CORRECTION_NOTE_REQUIRED");
}

@Test void approvalRollsBackWhenEvidenceIsNotFullyAccepted() {
  assertThatThrownBy(() -> store.decide(registrar, applicationId.toString(), "approve", null))
      .extracting("code").isEqualTo("EVIDENCE_REVIEW_INCOMPLETE");
  assertThat(applications.find(applicationId).orElseThrow().status()).isEqualTo("SUBMITTED");
  assertThat(certificates.findByApplicationId(applicationId)).isEmpty();
}
```

Add tests proving correction requires a reviewed correction item, invalidates both declarations, writes history, and transitions atomically; rejection still works with a reason before review completion; only registrars can review; stale review writes fail; certificate failure still rolls approval back.

- [ ] **Step 2: Run RED**

Run: `\.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=RegistrarEvidenceServiceTest,RegistrarEvidenceApiTest,JdbcCertificateRepositoryTest,ApplicationLifecycleTest' test`

Expected: registrar review route and decision gates are absent.

- [ ] **Step 3: Implement registrar review and transactional gates**

Add `POST /api/registrar/applications/{id}/evidence/{type}/review`. In `Store.decide`, before correction transition call `requireCorrectionReady` then invalidate declarations inside the same transaction; before approval transition call `requireApprovalReady`. Do not weaken the existing lifecycle policy or certificate rollback behavior. Use the stable evidence error codes and statuses specified by the design.

- [ ] **Step 4: Run GREEN**

Run: `\.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=RegistrarEvidenceServiceTest,RegistrarEvidenceApiTest,JdbcCertificateRepositoryTest,ApplicationLifecycleTest' test`

Expected: all registrar, transaction, and lifecycle tests pass.

- [ ] **Step 5: Commit**

```powershell
git add backend/src/main/java/com/automarriage/evidence backend/src/main/java/com/automarriage/Store.java backend/src/main/java/com/automarriage/api/ApiExceptionHandler.java backend/src/test/java/com/automarriage
git commit -m "feat: gate registrar decisions on evidence review"
```

### Task 6: Concurrent and End-to-End Workflow Evidence

**Files:**
- Create: `backend/src/test/java/com/automarriage/evidence/EvidenceConcurrencyTest.java`
- Create: `backend/src/test/java/com/automarriage/EvidenceWorkflowApiTest.java`
- Modify: `backend/src/test/java/com/automarriage/PersistenceRestartTest.java`
- Modify: `backend/src/test/java/com/automarriage/PostgresIntegrationTest.java`

**Interfaces:**
- Consumes: all public APIs produced by Tasks 1–5.
- Produces: executable proof of one complete demo workflow and race/restart safety.

- [ ] **Step 1: Add forced concurrency and restart tests**

Use barriers/latches so two application contexts or threads attempt the same evidence replacement at expected version `1`; assert exactly one succeeds, one returns `STALE_EVIDENCE_VERSION`, and the stored version is `2`. Add a review-versus-approval race proving an application cannot become `APPROVED` unless the transaction observes all six accepted rows.

Extend restart coverage: create evidence/declarations in context A, close it, and read them in context B against the same PostgreSQL container.

- [ ] **Step 2: Add the complete MockMvc workflow test**

The test must execute:

1. citizen authenticates and creates/completes a valid draft;
2. citizen supplies all six evidence metadata rows and both declarations;
3. citizen submits;
4. registrar marks one item `CORRECTION_REQUIRED` with a note and requests correction;
5. citizen replaces that item and reconfirms both declarations;
6. citizen resubmits;
7. registrar accepts all six items and approves;
8. citizen retrieves the draft certificate;
9. anonymous caller verifies the public code.

Assert history order, versions, declaration invalidation/reconfirmation, one certificate row, and no binary/path/URL field in any response.

- [ ] **Step 3: Run the focused workflow suite**

Run: `\.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=EvidenceConcurrencyTest,EvidenceWorkflowApiTest,PersistenceRestartTest' test`

Expected: all workflow, race, and restart tests pass against PostgreSQL 17.

- [ ] **Step 4: Commit**

```powershell
git add backend/src/test/java/com/automarriage/evidence/EvidenceConcurrencyTest.java backend/src/test/java/com/automarriage/EvidenceWorkflowApiTest.java backend/src/test/java/com/automarriage/PersistenceRestartTest.java backend/src/test/java/com/automarriage/PostgresIntegrationTest.java
git commit -m "test: verify complete evidence correction workflow"
```

### Task 7: OpenAPI, Security, and Privacy Contract Evidence

**Files:**
- Modify: `backend/src/main/java/com/automarriage/evidence/EvidenceController.java`
- Modify: `backend/src/main/java/com/automarriage/ApiController.java`
- Modify: `backend/src/test/java/com/automarriage/ApplicationOpenApiTest.java`
- Create: `backend/src/test/java/com/automarriage/evidence/EvidenceSecurityTest.java`

**Interfaces:**
- Produces: generated OpenAPI schemas for evidence, declarations, registrar review, stable errors, bearer-or-cookie alternatives, `X-CSRF-Token`, and evidence version fields.
- Produces: executable privacy evidence that logs and responses contain no raw binary, caller path, or forbidden URL content.

- [ ] **Step 1: Write failing generated-OpenAPI assertions**

Assert all four new routes exist; citizen and registrar routes declare bearer-or-cookie security; unsafe operations declare `X-CSRF-Token`; request/response schemas expose filenames, opaque reference, closed enums, notes, timestamps, and versions but no `content`, `base64`, `path`, `url`, or persistence-only schema; 400/401/403/404/409 responses use `ApiError`.

- [ ] **Step 2: Write failing privacy/log tests**

Use Spring Boot output capture while submitting invalid filename/path/URL fields. Assert the supplied path/URL and authentication credentials do not appear in logs or error bodies. Query PostgreSQL and assert only validated filename plus backend-generated reference exist; no request JSON or binary-like field is persisted.

- [ ] **Step 3: Run RED**

Run: `\.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=ApplicationOpenApiTest,EvidenceSecurityTest' test`

Expected: generated contract lacks complete evidence documentation before annotation changes.

- [ ] **Step 4: Complete annotations and privacy-safe mappings**

Document operation summaries, security alternatives, CSRF header rules, request/response schemas, and stable errors. Keep public certificate verification anonymous. Do not add logging of request bodies or evidence metadata.

- [ ] **Step 5: Run GREEN and commit**

Run: `\.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=ApplicationOpenApiTest,EvidenceSecurityTest' test`

```powershell
git add backend/src/main/java/com/automarriage/evidence/EvidenceController.java backend/src/main/java/com/automarriage/ApiController.java backend/src/test/java/com/automarriage/ApplicationOpenApiTest.java backend/src/test/java/com/automarriage/evidence/EvidenceSecurityTest.java
git commit -m "test: document evidence workflow contract"
```

### Task 8: Delivery Documentation and Full Verification

**Files:**
- Modify: `README.md`
- Modify: `docs/context.md`
- Modify: `docs/implementation/gaps.md`
- Create: `specs/dev-007-document-evidence-workflow/context.md`
- Create: `specs/dev-007-document-evidence-workflow/test-plan-dev.md`
- Modify: `docs/test/test-strategy.md`

**Interfaces:**
- Consumes: verified behavior from Tasks 1–7.
- Produces: accurate operator/demo instructions and production-type-to-test traceability.

- [ ] **Step 1: Update demo/operator documentation**

Document the exact evidence checklist, declarations, citizen and registrar sequence, local OTP usage, correction/resubmission, certificate retrieval, and public verification. State prominently that no binary file is uploaded or legally verified.

- [ ] **Step 2: Synchronize gaps and context**

Add DEV-007 as complete only after the full suite passes. Keep GAP-005 open for object storage, GAP-006 open for OCR, and GAP-007 open for digital signing/legal issuance. Add a resolved workflow-metadata gap if needed; do not describe metadata simulation as resolving storage or legal verification.

- [ ] **Step 3: Create developer test traceability**

Map every production evidence type, repository, service, controller, readiness/decision integration, migration, and security contract to focused tests and acceptance criteria.

- [ ] **Step 4: Run full verification**

Run:

```powershell
.\backend\mvnw.cmd -f backend\pom.xml test
docker compose config --quiet
git diff --check
rg -n -i "TB[D]|TO[DO]|FIX[ME]" README.md docs/context.md docs/implementation/gaps.md specs/dev-007-document-evidence-workflow
```

Expected: Maven reports zero failures/errors/skips against PostgreSQL 17; Compose and diff checks exit `0`; placeholder scan returns no matches.

- [ ] **Step 5: Commit delivery documentation**

```powershell
git add README.md docs/context.md docs/implementation/gaps.md docs/test/test-strategy.md specs/dev-007-document-evidence-workflow
git commit -m "docs: deliver document evidence workflow"
```

## Final Acceptance

- Citizen evidence/declaration workflow is durable, authorized, state-gated, and optimistic.
- Submission cannot proceed without all six evidence rows and both declarations.
- Correction invalidates declarations; replacement and reconfirmation permit resubmission.
- Approval cannot proceed until every evidence item is accepted and creates exactly one draft certificate.
- The public verification code resolves the approved draft certificate.
- No binary content, paths, URLs, legal-verification claim, or caller-selected storage reference is accepted or persisted.
- PostgreSQL migration upgrade, restart, forced races, MockMvc workflow, OpenAPI, log secrecy, full suite, Compose, and documentation checks pass.
