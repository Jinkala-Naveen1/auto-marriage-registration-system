# Citizen Application Form and Drafts Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace unrestricted application maps with a typed, versioned citizen draft that can be created, incrementally saved, resumed, and listed without data loss.

**Architecture:** Use focused Java records for the public draft contract and an `ApplicationPayloadCodec` envelope for JSONB persistence. Keep identity, ownership, lifecycle, history, timestamps, and optimistic version in existing relational columns; preserve unmapped prototype values in an internal compatibility map that clients cannot write.

**Tech Stack:** Java 21, Spring Boot 3.5.3, Spring MVC, Jakarta Validation, Jackson, Spring JDBC, PostgreSQL 17, Flyway, Testcontainers, JUnit 5, MockMvc, springdoc-openapi 2.8.17.

## Global Constraints

- Scope is structured form entry and durable drafts only; uploads, OCR, declarations, submission-policy redesign, registrar changes, frontend implementation, and authentication changes are excluded.
- PostgreSQL remains authoritative and `marriage_applications.payload` remains JSONB.
- Drafts may be incomplete, but every supplied value must satisfy its applicable field and cross-field rules.
- Unknown client fields and server-owned fields are rejected.
- Draft updates require quoted `If-Match` and retain the existing HTTP 409 stale-write behavior.
- Unicode names and addresses are supported; validation must not assume English-only input.
- Existing prototype payload values must be mapped or retained, never silently discarded.
- Every persistence test uses the existing PostgreSQL 17 Testcontainers harness.

---

## File structure

Create a focused `draft` package rather than growing `Store.java` further:

- `draft/ApplicationDraft.java`: public editable aggregate and schema version.
- `draft/PartyDraft.java`, `IdentityMetadataDraft.java`, `AddressDraft.java`, `ApplicationMetadataDraft.java`, `MarriageDetailsDraft.java`, `WitnessDraft.java`, `DraftProgress.java`: nested form sections.
- `draft/DraftStep.java`, `DraftSection.java`: closed progress vocabularies.
- `draft/DraftViolation.java`: stable validation error value.
- `draft/DraftValidationService.java`: cross-field rules that annotations cannot express.
- `draft/DraftValidationException.java`, `DraftSchemaCompatibilityException.java`: stable domain failures.
- `draft/ApplicationPayload.java`: persistence-only envelope containing typed content and retained legacy values.
- `draft/ApplicationPayloadCodec.java`: current-schema serialization and prototype compatibility mapping.
- `api/ApplicationResponse.java`, `ApplicationSummary.java`, `ApiError.java`: typed public responses.
- `api/ApiExceptionHandler.java`: stable validation and compatibility responses.

Existing controller, service, record, repository, and tests are changed only where they consume these interfaces.

---

### Task 1: Typed draft model and validation

**Files:**
- Create: `backend/src/main/java/com/automarriage/draft/ApplicationDraft.java`
- Create: `backend/src/main/java/com/automarriage/draft/PartyDraft.java`
- Create: `backend/src/main/java/com/automarriage/draft/IdentityMetadataDraft.java`
- Create: `backend/src/main/java/com/automarriage/draft/AddressDraft.java`
- Create: `backend/src/main/java/com/automarriage/draft/ApplicationMetadataDraft.java`
- Create: `backend/src/main/java/com/automarriage/draft/MarriageDetailsDraft.java`
- Create: `backend/src/main/java/com/automarriage/draft/WitnessDraft.java`
- Create: `backend/src/main/java/com/automarriage/draft/DraftProgress.java`
- Create: `backend/src/main/java/com/automarriage/draft/DraftStep.java`
- Create: `backend/src/main/java/com/automarriage/draft/DraftSection.java`
- Create: `backend/src/main/java/com/automarriage/draft/DraftViolation.java`
- Create: `backend/src/main/java/com/automarriage/draft/DraftValidationService.java`
- Create: `backend/src/main/java/com/automarriage/draft/DraftValidationException.java`
- Test: `backend/src/test/java/com/automarriage/draft/DraftValidationServiceTest.java`

**Interfaces:**
- Consumes: Jakarta Validation already provided by `spring-boot-starter-validation`.
- Produces: `ApplicationDraft`, `DraftValidationService.validate(ApplicationDraft)`, and stable `DraftViolation(code, field, message)` values.

- [ ] **Step 1: Write failing validation tests**

```java
@Test void incompleteDraftIsValidButFutureBirthDateIsNot() {
  var empty = ApplicationDraft.empty();
  assertThat(service.validate(empty)).isEmpty();

  var bride = new PartyDraft("Lakshmi", LocalDate.now().plusDays(1), null, null, null);
  var invalid = new ApplicationDraft(1, null, bride, null, null, List.of(), DraftProgress.empty());
  assertThat(service.validate(invalid))
      .extracting(DraftViolation::code, DraftViolation::field)
      .contains(tuple("DATE_IN_FUTURE", "bride.dateOfBirth"));
}

@Test void marriageCannotPrecedeBirthAndAvailableIdentityMustDiffer() {
  var identity = new IdentityMetadataDraft("AADHAAR_LAST4", "1234");
  var bride = new PartyDraft("Sita", LocalDate.of(2000, 1, 1), null, identity, null);
  var groom = new PartyDraft("Ram", LocalDate.of(1999, 1, 1), null, identity, null);
  var draft = new ApplicationDraft(1, null, bride, groom,
      new MarriageDetailsDraft(LocalDate.of(1998, 1, 1), null, null, null, null),
      List.of(), DraftProgress.empty());
  assertThat(service.validate(draft)).extracting(DraftViolation::code)
      .contains("MARRIAGE_BEFORE_BIRTH", "PARTIES_NOT_DISTINCT");
}
```

- [ ] **Step 2: Run the tests and verify RED**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=DraftValidationServiceTest' test`

Expected: test compilation fails because the `draft` types do not exist.

- [ ] **Step 3: Implement immutable nested records and stable violations**

Use nullable nested sections to permit partial drafts. Apply annotations only to supplied strings, for example:

```java
public record PartyDraft(
    @Size(max = 200) String legalName,
    LocalDate dateOfBirth,
    @Pattern(regexp = "^\\d{10}$") String mobileNumber,
    @Valid IdentityMetadataDraft identity,
    @Valid AddressDraft address) {}

public record ApplicationDraft(
    int schemaVersion,
    @Valid ApplicationMetadataDraft application,
    @Valid PartyDraft bride,
    @Valid PartyDraft groom,
    @Valid MarriageDetailsDraft marriage,
    @Valid List<WitnessDraft> witnesses,
    @Valid DraftProgress progress) {
  public static final int CURRENT_SCHEMA_VERSION = 1;
  public static ApplicationDraft empty() {
    return new ApplicationDraft(1, null, null, null, null, List.of(), DraftProgress.empty());
  }
}

public record DraftViolation(String code, String field, String message) {}
```

Make witness IDs UUIDs. Limit current-step and completed-section values to explicit enums. Allow Unicode non-blank names up to 200 characters, address lines up to 300, postal codes up to 12, and identity values up to 100.

- [ ] **Step 4: Implement cross-field validation**

`DraftValidationService.validate` combines Jakarta violations with these exact rules:

```java
if (birth != null && birth.isAfter(LocalDate.now(clock)))
  violations.add(new DraftViolation("DATE_IN_FUTURE", path, "Date of birth cannot be in the future"));
if (marriageDate != null && birth != null && marriageDate.isBefore(birth))
  violations.add(new DraftViolation("MARRIAGE_BEFORE_BIRTH", path, "Marriage date cannot precede date of birth"));
if (sameNonBlankIdentity(draft.bride(), draft.groom()))
  violations.add(new DraftViolation("PARTIES_NOT_DISTINCT", "groom.identity", "Bride and groom identity metadata must differ"));
```

Sort violations by field then code so API tests are deterministic.

- [ ] **Step 5: Run focused tests and commit**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=DraftValidationServiceTest' test`

Expected: all validation tests pass.

```bash
git add backend/src/main/java/com/automarriage/draft backend/src/test/java/com/automarriage/draft
git commit -m "feat: define typed application drafts"
```

---

### Task 2: Versioned JSONB payload codec and prototype compatibility

**Files:**
- Create: `backend/src/main/java/com/automarriage/draft/ApplicationPayload.java`
- Create: `backend/src/main/java/com/automarriage/draft/ApplicationPayloadCodec.java`
- Create: `backend/src/main/java/com/automarriage/draft/DraftSchemaCompatibilityException.java`
- Test: `backend/src/test/java/com/automarriage/draft/ApplicationPayloadCodecTest.java`

**Interfaces:**
- Consumes: `ApplicationDraft.CURRENT_SCHEMA_VERSION` from Task 1 and Jackson `ObjectMapper`.
- Produces: `ApplicationPayload(ApplicationDraft draft, Map<String, JsonNode> retainedLegacy)`, `String encode(ApplicationPayload)`, and `ApplicationPayload decode(String)`.

- [ ] **Step 1: Write failing current and legacy codec tests**

```java
@Test void currentPayloadRoundTripsWithoutLoss() {
  var payload = new ApplicationPayload(fixture.completeDraft(), Map.of());
  assertThat(codec.decode(codec.encode(payload))).isEqualTo(payload);
}

@Test void prototypePayloadMapsKnownFieldsAndRetainsExcludedValues() {
  var legacy = """
      {"brideName":"Sita","groomName":"Ram","marriageDate":"2026-01-02",
       "venue":"Hyderabad","documentTypes":["BRIDE_ID"],"customOldValue":7}
      """;
  var decoded = codec.decode(legacy);
  assertThat(decoded.draft().bride().legalName()).isEqualTo("Sita");
  assertThat(decoded.draft().groom().legalName()).isEqualTo("Ram");
  assertThat(decoded.retainedLegacy()).containsKeys("documentTypes", "customOldValue");
}

@Test void unsupportedVersionFailsExplicitly() {
  assertThatThrownBy(() -> codec.decode("{\"schemaVersion\":99,\"draft\":{}}"))
      .isInstanceOf(DraftSchemaCompatibilityException.class)
      .hasMessageContaining("Unsupported draft schema version: 99");
}
```

- [ ] **Step 2: Run the codec test and verify RED**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=ApplicationPayloadCodecTest' test`

Expected: test compilation fails because `ApplicationPayloadCodec` is missing.

- [ ] **Step 3: Implement the persistence envelope**

Persist this exact shape for new drafts:

```json
{
  "schemaVersion": 1,
  "draft": {
    "application": null,
    "bride": null,
    "groom": null,
    "marriage": null,
    "witnesses": [],
    "progress": {"currentStep":"APPLICATION","completedSections":[]}
  },
  "retainedLegacy": {}
}
```

The public API never accepts `retainedLegacy`. `encode` always writes the current version. `decode` accepts the current envelope or a prototype root object without `schemaVersion`.

- [ ] **Step 4: Implement deterministic prototype mapping**

Map `brideName`, `brideDateOfBirth`, `groomName`, `groomDateOfBirth`, `marriageDate`, `venue`, `address`, and legacy witness objects into typed fields. Remove only successfully mapped keys from a copied object; store every remaining key in `retainedLegacy`. Invalid legacy dates raise `DraftSchemaCompatibilityException` with the failing key and do not rewrite the database.

- [ ] **Step 5: Run codec tests and commit**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=ApplicationPayloadCodecTest' test`

Expected: all codec tests pass.

```bash
git add backend/src/main/java/com/automarriage/draft backend/src/test/java/com/automarriage/draft
git commit -m "feat: version application draft payloads"
```

---

### Task 3: Typed PostgreSQL repository boundary

**Files:**
- Modify: `backend/src/main/java/com/automarriage/persistence/ApplicationRecord.java`
- Modify: `backend/src/main/java/com/automarriage/persistence/ApplicationRepository.java`
- Modify: `backend/src/main/java/com/automarriage/persistence/JdbcApplicationRepository.java`
- Modify: `backend/src/test/java/com/automarriage/persistence/JdbcApplicationRepositoryTest.java`
- Modify: `backend/src/test/java/com/automarriage/persistence/RepositoryContractTest.java`

**Interfaces:**
- Consumes: `ApplicationPayload` and `ApplicationPayloadCodec` from Task 2.
- Produces: `ApplicationRecord.payload(): ApplicationPayload`, `create(UserRecord, ApplicationPayload, Instant)`, and `updatePayload(UUID, long, ApplicationPayload, Instant)`.

- [ ] **Step 1: Add failing PostgreSQL round-trip and compatibility tests**

```java
@Test void typedDraftRoundTripsThroughPostgres() {
  var created = repository.create(citizen, new ApplicationPayload(fixture.completeDraft(), Map.of()), now);
  assertThat(repository.findById(created.id()).orElseThrow().payload().draft())
      .isEqualTo(fixture.completeDraft());
}

@Test void prototypeJsonIsReadWithoutDiscardingLegacyValues() {
  UUID id = insertPrototypePayload("{\"brideName\":\"Sita\",\"documentTypes\":[\"BRIDE_ID\"]}");
  var payload = repository.findById(id).orElseThrow().payload();
  assertThat(payload.draft().bride().legalName()).isEqualTo("Sita");
  assertThat(payload.retainedLegacy()).containsKey("documentTypes");
}
```

- [ ] **Step 2: Run repository tests and verify RED**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=JdbcApplicationRepositoryTest,RepositoryContractTest' test`

Expected: compilation fails because repository signatures still use `Map<String,Object>`.

- [ ] **Step 3: Change the repository boundary to `ApplicationPayload`**

Replace map serialization helpers with the codec:

```java
private final ApplicationPayloadCodec payloadCodec;

private ApplicationPayload payload(String json) {
  return payloadCodec.decode(json);
}

private String json(ApplicationPayload payload) {
  return payloadCodec.encode(payload);
}
```

Remove `SERVER_FIELDS` and `editablePayload`; server-owned fields are no longer representable in the payload type. Keep the existing version-and-editable-status SQL predicates unchanged.

- [ ] **Step 4: Update repository fakes with strict contracts**

Update `RepositoryContractTest` fakes to validate application ID, owner, expected version, and editable status. Do not accept arbitrary IDs or versions. This closes the recorded broad-fake test debt for the touched interface.

- [ ] **Step 5: Run repository tests and commit**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=JdbcApplicationRepositoryTest,RepositoryContractTest' test`

Expected: repository and contract tests pass against PostgreSQL 17.

```bash
git add backend/src/main/java/com/automarriage/persistence backend/src/test/java/com/automarriage/persistence
git commit -m "refactor: persist typed application drafts"
```

---

### Task 4: Typed API responses and stable validation errors

**Files:**
- Create: `backend/src/main/java/com/automarriage/api/ApplicationResponse.java`
- Create: `backend/src/main/java/com/automarriage/api/ApplicationSummary.java`
- Create: `backend/src/main/java/com/automarriage/api/ApiError.java`
- Create: `backend/src/main/java/com/automarriage/api/ApiExceptionHandler.java`
- Modify: `backend/src/main/java/com/automarriage/ApiController.java`
- Test: `backend/src/test/java/com/automarriage/ApplicationDraftApiTest.java`

**Interfaces:**
- Consumes: typed draft models and validation exceptions from Tasks 1–2.
- Produces: typed create/get/update responses, lightweight summaries, and `ApiError(String code, String message, List<FieldError> errors)`.

- [ ] **Step 1: Write failing MockMvc contract tests**

```java
mockMvc.perform(post("/api/applications").header(AUTHORIZATION, citizenToken)
    .contentType(APPLICATION_JSON)
    .content("{\"schemaVersion\":1,\"bride\":{\"legalName\":\"లక్ష్మి\"}}"))
    .andExpect(status().isOk())
    .andExpect(jsonPath("$.draft.bride.legalName").value("లక్ష్మి"))
    .andExpect(jsonPath("$.version").value(0));

mockMvc.perform(post("/api/applications").header(AUTHORIZATION, citizenToken)
    .contentType(APPLICATION_JSON)
    .content("{\"schemaVersion\":1,\"unknown\":true}"))
    .andExpect(status().isBadRequest())
    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
```

Also assert that `/applications/mine` omits full addresses and identity metadata while including party display names, status, updated time, and next action.

- [ ] **Step 2: Run API tests and verify RED**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=ApplicationDraftApiTest' test`

Expected: response paths fail because endpoints still return generic maps.

- [ ] **Step 3: Add typed response records and strict JSON binding**

Use `ApplicationResponse` for create/get/update and `ApplicationSummary` for mine. Add this application setting:

```yaml
spring:
  jackson:
    deserialization:
      fail-on-unknown-properties: true
```

Do not include `retainedLegacy` in any public response. Keep history as a typed `ApplicationHistoryItem` rather than a map.

- [ ] **Step 4: Add centralized stable error mapping**

Return:

```json
{
  "code": "DRAFT_VALIDATION_FAILED",
  "message": "Draft contains invalid values",
  "errors": [{"code":"DATE_IN_FUTURE","field":"bride.dateOfBirth","message":"Date of birth cannot be in the future"}]
}
```

Map malformed JSON and unknown properties to HTTP 400 `INVALID_REQUEST`, validation violations to HTTP 400 `DRAFT_VALIDATION_FAILED`, unsupported schema versions to HTTP 409 `UNSUPPORTED_DRAFT_SCHEMA`, and preserve the existing HTTP 409 stale-version message.

- [ ] **Step 5: Run focused API tests and commit**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=ApplicationDraftApiTest,OptimisticUpdateApiTest' test`

Expected: typed contract tests and prior `If-Match` tests pass.

```bash
git add backend/src/main/java/com/automarriage/api backend/src/main/java/com/automarriage/ApiController.java backend/src/main/resources/application.yml backend/src/test/java/com/automarriage/ApplicationDraftApiTest.java
git commit -m "feat: expose typed application draft API"
```

---

### Task 5: Draft service integration, ownership, resume, and compatibility

**Files:**
- Modify: `backend/src/main/java/com/automarriage/Store.java`
- Modify: `backend/src/test/java/com/automarriage/EndToEndApiTest.java`
- Modify: `backend/src/test/java/com/automarriage/StoreOptimisticUpdateTest.java`
- Modify: `backend/src/test/java/com/automarriage/PersistenceRestartTest.java`

**Interfaces:**
- Consumes: typed repository and response contracts from Tasks 3–4.
- Produces: `create(User, ApplicationDraft)`, `update(User, String, long, ApplicationDraft)`, `get`, and `mine` with canonical typed results.

- [ ] **Step 1: Write failing save/resume/ownership tests**

```java
@Test void citizenCanPartiallySaveAndResumeTypedDraft() throws Exception {
  var created = createDraft("{\"schemaVersion\":1,\"bride\":{\"legalName\":\"Sita\"}}");
  var saved = putDraft(created.id(), created.version(),
      "{\"schemaVersion\":1,\"bride\":{\"legalName\":\"Sita\"},"
          + "\"progress\":{\"currentStep\":\"GROOM\",\"completedSections\":[\"BRIDE\"]}}");
  assertThat(getDraft(created.id())).isEqualTo(saved);
}

@Test void anotherCitizenCannotReadOrUpdateDraft() {
  assertThat(readAs(otherCitizen, ownedDraft.id()).status()).isEqualTo(403);
  assertThat(updateAs(otherCitizen, ownedDraft.id(), ownedDraft.version()).status()).isEqualTo(403);
}
```

- [ ] **Step 2: Run service/API tests and verify RED**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=EndToEndApiTest,StoreOptimisticUpdateTest,PersistenceRestartTest' test`

Expected: compilation or assertions fail because `Store` still merges maps.

- [ ] **Step 3: Integrate validation and canonical replacement updates**

Inject `DraftValidationService`. For create and update, validate the entire supplied typed draft, throw one `DraftValidationException` containing all sorted violations, wrap it in `ApplicationPayload`, and persist it. Do not merge arbitrary keys in `Store`; the request is the complete editable draft.

Keep the exact snapshot-version guard:

```java
if (expectedVersion != current.version())
  throw stale(new StaleApplicationVersionException());
return response(applicationRepository.updatePayload(
    current.id(), current.version(), payload, Instant.now()));
```

- [ ] **Step 4: Preserve prototype submission compatibility explicitly**

Move the current prototype submission field lookup behind `LegacySubmissionCompatibility`. It may read recognized typed values and retained prototype keys, but it must not introduce new submission requirements. Add a test proving an existing prototype draft can still follow its previously supported submission path. Document this adapter as temporary and do not expose `retainedLegacy` publicly.

- [ ] **Step 5: Run focused service and restart tests and commit**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=EndToEndApiTest,StoreOptimisticUpdateTest,PersistenceRestartTest' test`

Expected: partial save/resume, ownership, compatibility, concurrency, and restart tests pass.

```bash
git add backend/src/main/java/com/automarriage/Store.java backend/src/main/java/com/automarriage/draft backend/src/test/java/com/automarriage/EndToEndApiTest.java backend/src/test/java/com/automarriage/StoreOptimisticUpdateTest.java backend/src/test/java/com/automarriage/PersistenceRestartTest.java
git commit -m "feat: support resumable citizen drafts"
```

---

### Task 6: OpenAPI contract and synchronized delivery evidence

**Files:**
- Modify: `backend/pom.xml`
- Create: `backend/src/test/java/com/automarriage/ApplicationOpenApiTest.java`
- Modify: `README.md`
- Modify: `docs/context.md`
- Modify: `docs/implementation/gaps.md`
- Create: `specs/dev-003-citizen-application-drafts/test-plan-dev.md`
- Create: `specs/dev-003-citizen-application-drafts/context.md`

**Interfaces:**
- Consumes: final typed MVC contract from Tasks 4–5.
- Produces: `/v3/api-docs`, executable schema assertions, setup documentation, and capability evidence.

- [ ] **Step 1: Add springdoc and a failing OpenAPI test**

Add the Spring Boot 3.5-compatible API-only starter documented by springdoc:

```xml
<dependency>
  <groupId>org.springdoc</groupId>
  <artifactId>springdoc-openapi-starter-webmvc-api</artifactId>
  <version>2.8.17</version>
</dependency>
```

```java
@Test void openApiPublishesTypedDraftSchemas() throws Exception {
  mockMvc.perform(get("/v3/api-docs"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.components.schemas.ApplicationDraft").exists())
      .andExpect(jsonPath("$.components.schemas.PartyDraft.properties.legalName.maxLength").value(200))
      .andExpect(jsonPath("$.paths['/api/applications/{id}'].put.parameters[?(@.name=='If-Match')]").exists())
      .andExpect(jsonPath("$.components.schemas.ApiError").exists());
}
```

- [ ] **Step 2: Run the OpenAPI test and verify RED**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=ApplicationOpenApiTest' test`

Expected: dependency/schema assertions fail before the OpenAPI starter and annotations are complete.

- [ ] **Step 3: Complete schema annotations and make the contract test pass**

Add `@Schema` descriptions and examples only where Java validation metadata cannot express the contract. Do not duplicate constraints in prose annotations. Ensure server-owned fields are read-only and `retainedLegacy` is absent.

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=ApplicationOpenApiTest' test`

Expected: OpenAPI contract test passes.

- [ ] **Step 4: Run the full backend verification**

Run: `.\backend\mvnw.cmd -f backend\pom.xml test`

Expected: zero failures and zero errors, including all PostgreSQL 17 integration tests.

Run: `docker compose config --quiet`

Expected: exit 0.

- [ ] **Step 5: Synchronize documentation and the gap register**

Update README with typed draft endpoints and `/v3/api-docs`. Add a Dev test map that links every new production type to focused tests. Close GAP-012 only if the repository fakes now enforce strict IDs/versions/states. Add explicit gaps for deferred frontend wizard, uploads, OCR, submission-readiness redesign, or schema migration limits only where they are not already represented.

- [ ] **Step 6: Commit the verified delivery evidence**

```bash
git add backend/pom.xml backend/src/main/java backend/src/test/java README.md docs/context.md docs/implementation/gaps.md specs/dev-003-citizen-application-drafts
git commit -m "docs: synchronize citizen draft delivery"
```

Run: `git status --short --branch && git diff --check HEAD~1..HEAD`

Expected: only known user-owned untracked files remain; the committed diff has no whitespace errors.

---

## Final review checklist

- Every CAD-1 through CAD-6 acceptance criterion maps to an executable test.
- Empty and partial drafts save successfully; invalid supplied fields do not.
- Typed current payloads and prototype payloads round-trip without recognized-value loss.
- Unknown request fields and server-owned fields are rejected.
- Citizen ownership and editable-state checks remain enforced.
- Stale autosaves cannot overwrite newer content or consume a concurrent transition.
- List responses omit full identity and address content.
- OpenAPI contains typed nested schemas, constraints, errors, and `If-Match`.
- Existing authentication, registrar, certificate, and persistence-restart tests remain green.
- PostgreSQL 17 full suite and Docker Compose configuration pass.
