# Submission Readiness and Lifecycle Hardening Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace prototype submission checks with typed readiness rules, explicit lifecycle authorization, source-state-safe transitions, and durable idempotent submission.

**Architecture:** Pure domain services own readiness and lifecycle decisions. A focused submission service coordinates ownership, optimistic versioning, durable idempotency, and one transactional PostgreSQL transition; `Store` remains the HTTP-facing facade and delegates submission. Idempotency stores the canonical successful response so retries remain stable after later lifecycle changes or process restarts.

**Tech Stack:** Java 21, Spring Boot 3.5.3, Spring MVC, Jackson, Spring JDBC, PostgreSQL 17, Flyway, Testcontainers, JUnit 5, AssertJ, MockMvc, springdoc-openapi 2.8.17.

## Global Constraints

- Retain lifecycle states `DRAFT`, `SUBMITTED`, `CORRECTION_REQUESTED`, `APPROVED`, and `REJECTED`; do not add `UNDER_REVIEW`.
- Require quoted `If-Match` and `Idempotency-Key` on submission.
- Accept idempotency keys only when they contain 8–128 ASCII letters, digits, `.`, `_`, `:`, or `-`.
- Readiness uses only current typed draft and witness data; documents, declarations, identity metadata, mobile numbers, and full postal addresses remain optional.
- Only citizens may submit/resubmit their own application; only registrars may request correction, reject, or approve.
- Automation never approves or rejects an application.
- PostgreSQL remains authoritative and every persistence integration test uses PostgreSQL 17 Testcontainers.
- Every production change follows red/green/refactor; do not write production code before observing its focused test fail.
- Unknown public JSON fields and internal retained legacy values remain unavailable to clients.

---

## File structure

- `submission/SubmissionViolation.java`: stable readiness violation value.
- `submission/SubmissionReadinessService.java`: pure readiness evaluation.
- `submission/SubmissionNotReadyException.java`: sorted readiness failure.
- `lifecycle/ApplicationLifecycle.java`: closed transition and actor policy.
- `lifecycle/InvalidLifecycleTransitionException.java`: stable invalid-transition failure.
- `persistence/IdempotencyRecord.java`: durable operation result.
- `persistence/IdempotencyRepository.java`: idempotency persistence port.
- `persistence/JdbcIdempotencyRepository.java`: PostgreSQL implementation.
- `submission/SubmissionService.java`: transactional submission orchestration.
- `api/ApiExceptionHandler.java`: stable readiness/lifecycle/idempotency errors.
- `ApiController.java`: submission precondition boundary.

### Task 1: Typed submission readiness

**Files:**
- Create: `backend/src/main/java/com/automarriage/submission/SubmissionViolation.java`
- Create: `backend/src/main/java/com/automarriage/submission/SubmissionNotReadyException.java`
- Create: `backend/src/main/java/com/automarriage/submission/SubmissionReadinessService.java`
- Test: `backend/src/test/java/com/automarriage/submission/SubmissionReadinessServiceTest.java`

**Interfaces:**
- Consumes: `DraftValidationService.validate(ApplicationDraft)`.
- Produces: `List<SubmissionViolation> SubmissionReadinessService.evaluate(ApplicationDraft)` and `void requireReady(ApplicationDraft)`.

- [ ] **Step 1: Write failing tests for missing fields and deterministic ordering**

```java
@Test
void incompleteDraftReturnsStableSortedSubmissionViolations() {
  var violations = service.evaluate(ApplicationDraft.empty());

  assertThat(violations).extracting(SubmissionViolation::code, SubmissionViolation::field)
      .containsExactly(
          tuple("REQUIRED_FOR_SUBMISSION", "bride.dateOfBirth"),
          tuple("REQUIRED_FOR_SUBMISSION", "bride.legalName"),
          tuple("REQUIRED_FOR_SUBMISSION", "groom.dateOfBirth"),
          tuple("REQUIRED_FOR_SUBMISSION", "groom.legalName"),
          tuple("REQUIRED_FOR_SUBMISSION", "marriage.marriageDate"),
          tuple("REQUIRED_FOR_SUBMISSION", "marriage.place"),
          tuple("REQUIRED_FOR_SUBMISSION", "marriage.venue"),
          tuple("WITNESS_COUNT_OUT_OF_RANGE", "witnesses"));
}
```

- [ ] **Step 2: Write failing age-boundary and witness-name tests**

```java
@Test
void eighteenthBirthdayIsReadyButOneDayYoungerIsNot() {
  var marriageDate = LocalDate.of(2026, 8, 9);
  assertThat(service.evaluate(completeDraft(
      marriageDate.minusYears(18), marriageDate.minusYears(20), marriageDate))).isEmpty();

  assertThat(service.evaluate(completeDraft(
      marriageDate.minusYears(18).plusDays(1), marriageDate.minusYears(20), marriageDate)))
      .extracting(SubmissionViolation::code, SubmissionViolation::field)
      .contains(tuple("PARTY_UNDER_MINIMUM_AGE", "bride.dateOfBirth"));
}

@Test
void everyWitnessRequiresALegalName() {
  var draft = completeDraftWithWitnesses(
      new WitnessDraft(UUID.randomUUID(), "Witness One", null, null, null),
      new WitnessDraft(UUID.randomUUID(), " ", null, null, null));

  assertThat(service.evaluate(draft))
      .extracting(SubmissionViolation::code, SubmissionViolation::field)
      .contains(tuple("REQUIRED_FOR_SUBMISSION", "witnesses[1].legalName"));
}
```

- [ ] **Step 3: Run tests and verify RED**

Run: `..\backend\mvnw.cmd -f ..\backend\pom.xml '-Dtest=SubmissionReadinessServiceTest' test` from `backend/`, or `backend\mvnw.cmd -f backend\pom.xml '-Dtest=SubmissionReadinessServiceTest' test` from the repository root.

Expected: test compilation fails because the `submission` types do not exist.

- [ ] **Step 4: Implement stable values and readiness evaluation**

```java
public record SubmissionViolation(String code, String field, String message) {}

@Service
public final class SubmissionReadinessService {
  private static final Comparator<SubmissionViolation> ORDER = Comparator
      .comparing(SubmissionViolation::field)
      .thenComparing(SubmissionViolation::code);

  private final DraftValidationService draftValidation;

  public SubmissionReadinessService(DraftValidationService draftValidation) {
    this.draftValidation = draftValidation;
  }

  public List<SubmissionViolation> evaluate(ApplicationDraft draft) {
    var violations = new ArrayList<SubmissionViolation>();
    draftValidation.validate(draft).forEach(value -> violations.add(
        new SubmissionViolation(value.code(), value.field(), value.message())));
    requirePartyFields(violations, draft.bride(), "bride");
    requirePartyFields(violations, draft.groom(), "groom");
    requireMarriageFields(violations, draft.marriage());
    requireWitnesses(violations, draft.witnesses());
    requireAdultOnMarriageDate(violations, draft.bride(), "bride", draft.marriage());
    requireAdultOnMarriageDate(violations, draft.groom(), "groom", draft.marriage());
    return violations.stream().sorted(ORDER).distinct().toList();
  }

  public void requireReady(ApplicationDraft draft) {
    var violations = evaluate(draft);
    if (!violations.isEmpty()) throw new SubmissionNotReadyException(violations);
  }

  private void requirePartyFields(List<SubmissionViolation> out, PartyDraft party, String path) {
    if (party == null || isBlank(party.legalName())) addRequired(out, path + ".legalName");
    if (party == null || party.dateOfBirth() == null) addRequired(out, path + ".dateOfBirth");
  }

  private void requireMarriageFields(List<SubmissionViolation> out, MarriageDetailsDraft marriage) {
    if (marriage == null || marriage.marriageDate() == null) addRequired(out, "marriage.marriageDate");
    if (marriage == null || isBlank(marriage.place())) addRequired(out, "marriage.place");
    if (marriage == null || isBlank(marriage.venue())) addRequired(out, "marriage.venue");
  }

  private void requireWitnesses(List<SubmissionViolation> out, List<WitnessDraft> witnesses) {
    if (witnesses.size() < 2) {
      out.add(new SubmissionViolation("WITNESS_COUNT_OUT_OF_RANGE", "witnesses",
          "At least two witnesses are required for submission"));
    }
    for (int index = 0; index < witnesses.size(); index++) {
      if (isBlank(witnesses.get(index).legalName())) addRequired(out, "witnesses[" + index + "].legalName");
    }
  }

  private void requireAdultOnMarriageDate(List<SubmissionViolation> out, PartyDraft party,
      String path, MarriageDetailsDraft marriage) {
    if (party == null || party.dateOfBirth() == null || marriage == null || marriage.marriageDate() == null) return;
    if (party.dateOfBirth().plusYears(18).isAfter(marriage.marriageDate())) {
      out.add(new SubmissionViolation("PARTY_UNDER_MINIMUM_AGE", path + ".dateOfBirth",
          "Party must be at least 18 on the marriage date"));
    }
  }

  private void addRequired(List<SubmissionViolation> out, String field) {
    out.add(new SubmissionViolation("REQUIRED_FOR_SUBMISSION", field,
        "Field is required for submission"));
  }

  private boolean isBlank(String value) {
    return value == null || value.isBlank();
  }
}
```

`SubmissionNotReadyException` stores an immutable, field/code-sorted list and uses message `Application is not ready for submission`.

- [ ] **Step 5: Run focused tests and commit**

Run: `backend\mvnw.cmd -f backend\pom.xml '-Dtest=SubmissionReadinessServiceTest,DraftValidationServiceTest' test`

Expected: all readiness and prior draft-validation tests pass.

```bash
git add backend/src/main/java/com/automarriage/submission backend/src/test/java/com/automarriage/submission
git commit -m "feat: define submission readiness rules"
```

---

### Task 2: Explicit lifecycle policy

**Files:**
- Create: `backend/src/main/java/com/automarriage/lifecycle/ApplicationLifecycle.java`
- Create: `backend/src/main/java/com/automarriage/lifecycle/InvalidLifecycleTransitionException.java`
- Test: `backend/src/test/java/com/automarriage/lifecycle/ApplicationLifecycleTest.java`

**Interfaces:**
- Consumes: source status, target status, and actor role strings already persisted by the prototype.
- Produces: `void ApplicationLifecycle.requireAllowed(String from, String to, String actorRole)`.

- [ ] **Step 1: Write the failing transition-matrix test**

```java
@ParameterizedTest
@CsvSource({
    "DRAFT,SUBMITTED,CITIZEN",
    "CORRECTION_REQUESTED,SUBMITTED,CITIZEN",
    "SUBMITTED,CORRECTION_REQUESTED,REGISTRAR",
    "SUBMITTED,REJECTED,REGISTRAR",
    "SUBMITTED,APPROVED,REGISTRAR"
})
void permitsOnlySupportedActorTransitions(String from, String to, String role) {
  assertThatCode(() -> lifecycle.requireAllowed(from, to, role)).doesNotThrowAnyException();
}

@ParameterizedTest
@CsvSource({
    "DRAFT,APPROVED,REGISTRAR",
    "SUBMITTED,APPROVED,CITIZEN",
    "APPROVED,SUBMITTED,CITIZEN",
    "REJECTED,CORRECTION_REQUESTED,REGISTRAR"
})
void rejectsUnsupportedTransitions(String from, String to, String role) {
  assertThatThrownBy(() -> lifecycle.requireAllowed(from, to, role))
      .isInstanceOf(InvalidLifecycleTransitionException.class)
      .hasMessage("Transition " + from + " -> " + to + " is not allowed for " + role);
}
```

- [ ] **Step 2: Run test and verify RED**

Run: `backend\mvnw.cmd -f backend\pom.xml '-Dtest=ApplicationLifecycleTest' test`

Expected: test compilation fails because lifecycle types are absent.

- [ ] **Step 3: Implement the closed transition table**

```java
@Component
public final class ApplicationLifecycle {
  private static final Set<Transition> ALLOWED = Set.of(
      new Transition("DRAFT", "SUBMITTED", "CITIZEN"),
      new Transition("CORRECTION_REQUESTED", "SUBMITTED", "CITIZEN"),
      new Transition("SUBMITTED", "CORRECTION_REQUESTED", "REGISTRAR"),
      new Transition("SUBMITTED", "REJECTED", "REGISTRAR"),
      new Transition("SUBMITTED", "APPROVED", "REGISTRAR"));

  public void requireAllowed(String from, String to, String actorRole) {
    if (!ALLOWED.contains(new Transition(from, to, actorRole))) {
      throw new InvalidLifecycleTransitionException(from, to, actorRole);
    }
  }

  private record Transition(String from, String to, String actorRole) {}
}
```

- [ ] **Step 4: Run focused tests and commit**

Run: `backend\mvnw.cmd -f backend\pom.xml '-Dtest=ApplicationLifecycleTest' test`

Expected: all lifecycle policy cases pass.

```bash
git add backend/src/main/java/com/automarriage/lifecycle backend/src/test/java/com/automarriage/lifecycle
git commit -m "feat: define application lifecycle policy"
```

---

### Task 3: Source-state-safe PostgreSQL transitions

**Files:**
- Modify: `backend/src/main/java/com/automarriage/persistence/ApplicationRepository.java`
- Modify: `backend/src/main/java/com/automarriage/persistence/JdbcApplicationRepository.java`
- Modify: `backend/src/test/java/com/automarriage/persistence/JdbcApplicationRepositoryTest.java`
- Modify: `backend/src/test/java/com/automarriage/persistence/RepositoryContractTest.java`

**Interfaces:**
- Consumes: existing `transition(UUID, long, String, String, String, UserRecord, Instant)` signature.
- Produces: the same signature with SQL enforcement of `from`; zero updated rows continue to raise `StaleApplicationVersionException`.

- [ ] **Step 1: Add a failing repository test for a wrong source state**

```java
@Test
void transitionRequiresTheExpectedSourceStateInSql() {
  var owner = users.findOrCreateCitizen("9876543291");
  var created = repository.create(owner, payload("Sita"), now);

  assertThatThrownBy(() -> repository.transition(
      created.id(), created.version(), "SUBMITTED", "APPROVED", "invalid source", owner, now))
      .isInstanceOf(StaleApplicationVersionException.class);

  assertThat(repository.findById(created.id()).orElseThrow().status()).isEqualTo("DRAFT");
  assertThat(repository.findById(created.id()).orElseThrow().history()).hasSize(1);
}
```

- [ ] **Step 2: Run repository test and verify RED**

Run: `backend\mvnw.cmd -f backend\pom.xml '-Dtest=JdbcApplicationRepositoryTest#transitionRequiresTheExpectedSourceStateInSql' test`

Expected: assertion fails because current SQL updates using ID/version only.

- [ ] **Step 3: Add the expected-state predicate**

Change the transition update to:

```java
var updated = jdbc.update(
    "update marriage_applications set status = ?, updated_at = ?, version = version + 1 "
        + "where id = ? and version = ? and status = ?",
    to, timestamp(occurredAt), id, expectedVersion, from);
```

Insert history only after `requireUpdated(updated)` succeeds. Update repository fakes so they reject wrong IDs, versions, or source states.

- [ ] **Step 4: Run focused tests and commit**

Run: `backend\mvnw.cmd -f backend\pom.xml '-Dtest=JdbcApplicationRepositoryTest,RepositoryContractTest,StoreOptimisticUpdateTest' test`

Expected: repository, contract, and concurrency tests pass.

```bash
git add backend/src/main/java/com/automarriage/persistence backend/src/test/java/com/automarriage/persistence backend/src/test/java/com/automarriage/StoreOptimisticUpdateTest.java
git commit -m "fix: enforce lifecycle source state in transitions"
```

---

### Task 4: Durable idempotency persistence

**Files:**
- Create: `backend/src/main/resources/db/migration/V2__add_submission_idempotency.sql`
- Create: `backend/src/main/java/com/automarriage/persistence/IdempotencyRecord.java`
- Create: `backend/src/main/java/com/automarriage/persistence/IdempotencyRepository.java`
- Create: `backend/src/main/java/com/automarriage/persistence/JdbcIdempotencyRepository.java`
- Create: `backend/src/main/java/com/automarriage/submission/IdempotencyKeyReusedException.java`
- Test: `backend/src/test/java/com/automarriage/persistence/JdbcIdempotencyRepositoryTest.java`
- Modify: `backend/src/test/java/com/automarriage/PostgresIntegrationTest.java`

**Interfaces:**
- Produces: `Optional<IdempotencyRecord> find(UUID actorId, String operation, String key)`, `IdempotencyRecord reserve(...)`, and `IdempotencyRecord complete(...)`.
- `IdempotencyRecord` fields: actor ID, operation, key, fingerprint, application ID, resulting version, state, response JSON, created/completed instants.

- [ ] **Step 1: Add the Flyway migration and failing persistence tests**

```sql
create table operation_idempotency (
  actor_id uuid not null references users(id),
  operation varchar(64) not null,
  idempotency_key varchar(128) not null,
  request_fingerprint varchar(64) not null,
  application_id uuid not null references marriage_applications(id) on delete cascade,
  resulting_version bigint,
  state varchar(16) not null check (state in ('PENDING', 'COMPLETED')),
  response_json jsonb,
  created_at timestamptz not null,
  completed_at timestamptz,
  primary key (actor_id, operation, idempotency_key),
  check ((state = 'PENDING' and resulting_version is null and response_json is null and completed_at is null)
      or (state = 'COMPLETED' and resulting_version is not null and response_json is not null and completed_at is not null))
);
```

```java
@Test
void reserveAndCompleteRoundTripCanonicalResponse() {
  var reserved = repository.reserve(actor.id(), "SUBMIT_APPLICATION", "submit-key-001",
      fingerprint, application.id(), now);
  assertThat(reserved.state()).isEqualTo("PENDING");

  var completed = repository.complete(actor.id(), "SUBMIT_APPLICATION", "submit-key-001",
      application.id(), 1L, "{\"status\":\"SUBMITTED\"}", now.plusSeconds(1));

  assertThat(repository.find(actor.id(), "SUBMIT_APPLICATION", "submit-key-001"))
      .contains(completed);
}

@Test
void aKeyCannotBeReservedTwice() {
  repository.reserve(actor.id(), "SUBMIT_APPLICATION", "submit-key-002", fingerprint,
      application.id(), now);
  assertThatThrownBy(() -> repository.reserve(actor.id(), "SUBMIT_APPLICATION",
      "submit-key-002", fingerprint, application.id(), now))
      .isInstanceOf(DuplicateKeyException.class);
}
```

- [ ] **Step 2: Run test and verify RED**

Run: `backend\mvnw.cmd -f backend\pom.xml '-Dtest=JdbcIdempotencyRepositoryTest' test`

Expected: test compilation fails because repository types do not exist.

- [ ] **Step 3: Implement the JDBC repository with strict update predicates**

`complete` must update only the matching actor/operation/key row in `PENDING` state and matching application ID. It must require exactly one updated row. Deserialize `response_json` as a string without exposing it through application APIs.

- [ ] **Step 4: Extend the Flyway smoke assertion**

Update `PostgresIntegrationTestSmokeTest` to expect five tables and include `operation_idempotency` in its table-name query.

- [ ] **Step 5: Run focused tests and commit**

Run: `backend\mvnw.cmd -f backend\pom.xml '-Dtest=JdbcIdempotencyRepositoryTest,PostgresIntegrationTestSmokeTest' test`

Expected: migration and idempotency persistence tests pass against PostgreSQL 17.

```bash
git add backend/src/main/resources/db/migration backend/src/main/java/com/automarriage/persistence backend/src/main/java/com/automarriage/submission/IdempotencyKeyReusedException.java backend/src/test/java/com/automarriage/persistence backend/src/test/java/com/automarriage/PostgresIntegrationTest.java
git commit -m "feat: persist submission idempotency"
```

---

### Task 5: Transactional idempotent submission service

**Files:**
- Create: `backend/src/main/java/com/automarriage/submission/SubmissionService.java`
- Delete: `backend/src/main/java/com/automarriage/LegacySubmissionCompatibility.java`
- Modify: `backend/src/main/java/com/automarriage/Store.java`
- Test: `backend/src/test/java/com/automarriage/submission/SubmissionServiceTest.java`
- Modify: `backend/src/test/java/com/automarriage/EndToEndApiTest.java`
- Modify: `backend/src/test/java/com/automarriage/PersistenceRestartTest.java`
- Modify: `backend/src/test/java/com/automarriage/StoreOptimisticUpdateTest.java`

**Interfaces:**
- Produces: `ApplicationResponse SubmissionService.submit(UserRecord actor, UUID applicationId, long expectedVersion, String idempotencyKey)`.
- Consumes: `ApplicationRepository`, `IdempotencyRepository`, `SubmissionReadinessService`, `ApplicationLifecycle`, Jackson `ObjectMapper`, and `Clock`.

- [ ] **Step 1: Write failing service tests for success and canonical replay**

```java
@Test
void readyDraftTransitionsOnceAndIdenticalReplayReturnsStoredResponse() {
  var first = service.submit(owner, application.id(), 0L, "submit-key-101");
  var replay = service.submit(owner, application.id(), 0L, "submit-key-101");

  assertThat(first.status()).isEqualTo("SUBMITTED");
  assertThat(first.version()).isEqualTo(1L);
  assertThat(replay).isEqualTo(first);
  assertThat(applicationHistoryCount(application.id())).isEqualTo(2);
}

@Test
void sameKeyWithDifferentVersionIsRejected() {
  service.submit(owner, application.id(), 0L, "submit-key-102");
  assertThatThrownBy(() -> service.submit(owner, application.id(), 1L, "submit-key-102"))
      .isInstanceOf(IdempotencyKeyReusedException.class);
}
```

- [ ] **Step 2: Write failing tests for readiness, ownership, and stale version**

```java
@Test
void incompleteDraftDoesNotCreateAHistoryOrCompletedIdempotencyResult() {
  assertThatThrownBy(() -> service.submit(owner, incomplete.id(), 0L, "submit-key-103"))
      .isInstanceOf(SubmissionNotReadyException.class);
  assertThat(application(incomplete.id()).status()).isEqualTo("DRAFT");
  assertThat(idempotency.find(owner.id(), "SUBMIT_APPLICATION", "submit-key-103")).isEmpty();
}

@Test
void anotherCitizenCannotSubmitAndStaleVersionCannotSubmit() {
  assertThatThrownBy(() -> service.submit(otherCitizen, application.id(), 0L, "submit-key-104"))
      .isInstanceOf(ResponseStatusException.class)
      .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode())
          .isEqualTo(HttpStatus.FORBIDDEN));
  assertThatThrownBy(() -> service.submit(owner, application.id(), 99L, "submit-key-105"))
      .isInstanceOf(StaleApplicationVersionException.class);
}
```

- [ ] **Step 3: Run tests and verify RED**

Run: `backend\mvnw.cmd -f backend\pom.xml '-Dtest=SubmissionServiceTest' test`

Expected: test compilation fails because `SubmissionService` is absent.

- [ ] **Step 4: Implement fingerprinting, replay, and one transaction**

Use operation name `SUBMIT_APPLICATION`. Compute lowercase SHA-256 hex from this UTF-8 string:

```text
SUBMIT_APPLICATION\n<actor-uuid>\n<application-uuid>\n<expected-version>
```

The `@Transactional` method must:

- Check an existing record before loading current mutable state.
- Compare fingerprints with constant-time `MessageDigest.isEqual` over UTF-8 bytes.
- Deserialize and return `responseJson` for a matching completed replay.
- Verify ownership, version, lifecycle, and readiness before reserving a new key.
- Reserve the key, transition with expected source status, convert to `ApplicationResponse`, and complete the record with its JSON in the same transaction.
- On a duplicate-key race, reload the row; return an identical completed result or reject a mismatched fingerprint.

Replace `Store.submit(User, String)` with `Store.submit(User, String, long, String)` delegating to this service. Remove `LegacySubmissionCompatibility` and its retained `documentTypes` requirement.

- [ ] **Step 5: Update restart and prototype tests**

Change the prototype submission fixture so only mapped typed readiness fields and two named witnesses are required. Add a restart test that submits, recreates the Spring context, retries with the same key/version, and receives the original `ApplicationResponse`.

- [ ] **Step 6: Run focused tests and commit**

Run: `backend\mvnw.cmd -f backend\pom.xml '-Dtest=SubmissionServiceTest,EndToEndApiTest,PersistenceRestartTest,StoreOptimisticUpdateTest' test`

Expected: readiness, replay, ownership, concurrency guard, correction resubmission, prototype mapping, and restart replay tests pass.

```bash
git add backend/src/main/java/com/automarriage/Store.java backend/src/main/java/com/automarriage/submission backend/src/main/java/com/automarriage/LegacySubmissionCompatibility.java backend/src/test/java/com/automarriage
git commit -m "feat: submit applications idempotently"
```

---

### Task 6: HTTP contract, concurrent submission, OpenAPI, and delivery evidence

**Files:**
- Modify: `backend/src/main/java/com/automarriage/ApiController.java`
- Modify: `backend/src/main/java/com/automarriage/api/ApiExceptionHandler.java`
- Modify: `backend/src/main/java/com/automarriage/api/ApiError.java`
- Create: `backend/src/test/java/com/automarriage/SubmissionApiTest.java`
- Modify: `backend/src/test/java/com/automarriage/ApplicationOpenApiTest.java`
- Modify: `README.md`
- Modify: `docs/context.md`
- Modify: `docs/implementation/gaps.md`
- Create: `specs/dev-004-submission-lifecycle/context.md`
- Create: `specs/dev-004-submission-lifecycle/test-plan-dev.md`

**Interfaces:**
- HTTP request: `POST /api/applications/{id}/submit` with required `If-Match` and `Idempotency-Key` headers.
- Stable errors: `SUBMISSION_NOT_READY`, `INVALID_LIFECYCLE_TRANSITION`, `STALE_APPLICATION_VERSION`, and `IDEMPOTENCY_KEY_REUSED`.

- [ ] **Step 1: Write failing MockMvc header and readiness tests**

```java
mockMvc.perform(post("/api/applications/{id}/submit", id)
        .header(AUTHORIZATION, citizenToken))
    .andExpect(status().isPreconditionRequired());

mockMvc.perform(post("/api/applications/{id}/submit", id)
        .header(AUTHORIZATION, citizenToken)
        .header(IF_MATCH, "\"0\"")
        .header("Idempotency-Key", "bad key"))
    .andExpect(status().isBadRequest())
    .andExpect(jsonPath("$.code").value("INVALID_IDEMPOTENCY_KEY"));

mockMvc.perform(post("/api/applications/{id}/submit", incompleteId)
        .header(AUTHORIZATION, citizenToken)
        .header(IF_MATCH, "\"0\"")
        .header("Idempotency-Key", "submit-key-201"))
    .andExpect(status().isBadRequest())
    .andExpect(jsonPath("$.code").value("SUBMISSION_NOT_READY"))
    .andExpect(jsonPath("$.errors[0].field").value("bride.dateOfBirth"));
```

- [ ] **Step 2: Write failing replay and concurrency API tests**

Submit the same ready application twice with the same key/version and assert byte-equivalent response JSON plus exactly one `SUBMITTED` history row. Race two requests with different valid keys and the same version using an executor and barrier; assert one HTTP 200, one HTTP 409 `STALE_APPLICATION_VERSION`, and one transition.

- [ ] **Step 3: Run API tests and verify RED**

Run: `backend\mvnw.cmd -f backend\pom.xml '-Dtest=SubmissionApiTest' test`

Expected: missing preconditions or old submission behavior causes contract failures.

- [ ] **Step 4: Implement controller parsing and stable exception mapping**

Add required headers to `ApiController.submit`, reuse `expectedVersion`, and add:

```java
private static String idempotencyKey(String value) {
  if (value == null) throw new ResponseStatusException(
      HttpStatus.PRECONDITION_REQUIRED, "Idempotency-Key is required");
  if (!value.matches("[A-Za-z0-9._:-]{8,128}")) throw new InvalidIdempotencyKeyException();
  return value;
}
```

Map domain exceptions in `ApiExceptionHandler` to the exact stable codes above. `SubmissionNotReadyException` maps its violations into `ApiError.FieldError` values.

- [ ] **Step 5: Extend the OpenAPI contract test**

Assert the submit operation documents both headers as required, references `ApiError`, and exposes `SubmissionViolation`-compatible field errors without exposing idempotency response storage.

Run: `backend\mvnw.cmd -f backend\pom.xml '-Dtest=ApplicationOpenApiTest,SubmissionApiTest' test`

Expected: HTTP and OpenAPI tests pass.

- [ ] **Step 6: Run full verification**

Run: `backend\mvnw.cmd -f backend\pom.xml test`

Expected: zero failures and zero errors across all PostgreSQL 17 tests.

Run: `docker compose config --quiet`

Expected: exit 0.

- [ ] **Step 7: Synchronize documentation and gaps**

Document the two submission headers, readiness fields, stable replay semantics, and new Flyway table. Close GAP-013 and GAP-016 only when their mapped tests pass. Keep document, declaration, authentication, signing, and government-integration gaps open. Create a production-type-to-test map under `specs/dev-004-submission-lifecycle/test-plan-dev.md` with the final verified test count.

- [ ] **Step 8: Commit delivery evidence and verify the diff**

```bash
git add backend/src/main/java backend/src/test/java README.md docs/context.md docs/implementation/gaps.md specs/dev-004-submission-lifecycle
git commit -m "docs: synchronize submission lifecycle delivery"
git status --short --branch
git diff --check HEAD~1..HEAD
```

Expected: the worktree is clean and the committed diff has no whitespace errors.

---

## Final review checklist

- Every readiness field and age boundary has executable coverage.
- `If-Match` and `Idempotency-Key` are required and documented.
- Same-key identical replay returns the original canonical response after restart.
- Same-key mismatched replay returns `IDEMPOTENCY_KEY_REUSED`.
- Different-key concurrent submission produces one transition.
- SQL predicates on application ID, expected version, and expected source state.
- Invalid lifecycle transitions return a stable domain error.
- Correction resubmission follows the same readiness and replay rules.
- Prototype-only `documentTypes` is no longer a submission requirement.
- No new lifecycle state, document policy, declaration policy, or legal rule was invented.
- Full PostgreSQL 17 tests and Docker Compose validation pass.
