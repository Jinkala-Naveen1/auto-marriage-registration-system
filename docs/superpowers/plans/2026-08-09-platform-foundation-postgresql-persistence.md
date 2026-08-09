# Platform Foundation and PostgreSQL Persistence Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace volatile prototype domain storage with Flyway-managed PostgreSQL persistence while preserving the current HTTP behavior and explicitly leaving production authentication hardening to a later capability.

**Architecture:** Keep `ApiController` as the existing HTTP boundary and refactor `Store` into an application service that delegates users, applications, history, and certificates to focused repository ports. Implement those ports with Spring JDBC and PostgreSQL JSONB for the prototype’s flexible application payload, while promoting lifecycle, ownership, timestamps, and optimistic versioning to typed columns. Continue using in-memory bearer tokens for this slice so persistence work does not silently redefine identity/session policy.

**Tech Stack:** Java 21, Spring Boot 3.5.3, Spring JDBC, PostgreSQL 17, Flyway, Jackson, JUnit 5, AssertJ, Spring Boot Test, Testcontainers PostgreSQL.

## Global Constraints

- Execution requires the separately user-approved `dev-002` engineering capability ticket. The `dev-001` requirements baseline remains in Review pending Product / Government programme owner approval; this plan does not authorize implementation by itself.
- Preserve all current `/api` request paths and response fields during the persistence migration.
- PostgreSQL is the authoritative integration-test database; do not use H2 compatibility mode for repository or migration verification.
- Flyway owns schema changes under `backend/src/main/resources/db/migration/`.
- Persist application and certificate state; bearer-token persistence and production OTP behavior remain out of scope for the later identity/access capability.
- Preserve explicit registrar authority; persistence must not introduce automatic approval or legal-certificate claims.
- Each task follows red-green-refactor and ends with a focused commit.

---

## File structure

| Path | Responsibility |
|---|---|
| `backend/src/main/resources/db/migration/V1__create_persistent_prototype.sql` | Initial users, application-number sequence, applications, history, and certificates schema. |
| `backend/src/main/java/com/automarriage/persistence/UserRecord.java` | Typed persisted user projection. |
| `backend/src/main/java/com/automarriage/persistence/ApplicationRecord.java` | Typed application projection containing JSON payload plus lifecycle metadata. |
| `backend/src/main/java/com/automarriage/persistence/CertificateRecord.java` | Typed certificate projection. |
| `backend/src/main/java/com/automarriage/persistence/UserRepository.java` | User persistence port. |
| `backend/src/main/java/com/automarriage/persistence/ApplicationRepository.java` | Application and history persistence port with optimistic locking. |
| `backend/src/main/java/com/automarriage/persistence/CertificateRepository.java` | Certificate persistence and public-verification port. |
| `backend/src/main/java/com/automarriage/persistence/JdbcUserRepository.java` | Spring JDBC user adapter. |
| `backend/src/main/java/com/automarriage/persistence/JdbcApplicationRepository.java` | Spring JDBC application/history adapter. |
| `backend/src/main/java/com/automarriage/persistence/JdbcCertificateRepository.java` | Spring JDBC certificate adapter. |
| `backend/src/main/java/com/automarriage/Store.java` | Application service; tokens remain memory-resident while domain state moves behind repository ports. |
| `backend/src/main/java/com/automarriage/ApiController.java` | Delegates updates to `Store.update(...)` so writes are transactional and version-checked. |
| `backend/src/test/java/com/automarriage/PostgresIntegrationTest.java` | Shared PostgreSQL Testcontainers base and datasource properties. |
| `backend/src/test/java/com/automarriage/PersistenceRestartTest.java` | Proves persisted users, applications, history, and certificates survive a context restart. |
| `backend/src/test/java/com/automarriage/OptimisticUpdateApiTest.java` | Proves stale application versions return conflict. |

### Task 1: Establish the PostgreSQL migration and integration-test harness

**Files:**

- Modify: `backend/pom.xml`
- Create: `backend/src/main/resources/db/migration/V1__create_persistent_prototype.sql`
- Modify: `backend/src/main/resources/application.yml`
- Modify: `backend/src/test/resources/application.yml`
- Create: `backend/src/test/java/com/automarriage/PostgresIntegrationTest.java`
- Modify: `backend/src/test/java/com/automarriage/AuthApiTest.java`
- Modify: `backend/src/test/java/com/automarriage/EndToEndApiTest.java`

**Interfaces:**

- Produces: a migrated PostgreSQL datasource available to all integration tests.
- Produces schema objects: `users`, `marriage_applications`, `application_history`, `certificates`, and `application_number_seq`.

- [ ] **Step 1: Add a failing migration smoke test**

Create `PostgresIntegrationTest` as an abstract base with a static `PostgreSQLContainer<?>` and `@DynamicPropertySource`. Add a concrete nested or package-private smoke test that queries:

```java
@Autowired JdbcTemplate jdbc;

@Test
void flywayCreatesPersistentPrototypeTables() {
  assertThat(jdbc.queryForObject(
      "select count(*) from information_schema.tables "
          + "where table_schema='public' and table_name in "
          + "('users','marriage_applications','application_history','certificates')",
      Integer.class)).isEqualTo(4);
}
```

- [ ] **Step 2: Run the smoke test and verify the missing Testcontainers/migration failure**

Run:

```powershell
.\backend\mvnw.cmd -f backend\pom.xml -Dtest=PostgresIntegrationTest test
```

Expected: FAIL because the Testcontainers/Flyway dependencies or migrated tables do not exist.

- [ ] **Step 3: Add exact runtime and test dependencies**

Add `org.flywaydb:flyway-core`, `org.flywaydb:flyway-database-postgresql`, and test-scoped `org.springframework.boot:spring-boot-testcontainers`, `org.testcontainers:junit-jupiter`, and `org.testcontainers:postgresql`. Remove the H2 runtime dependency after every integration test uses PostgreSQL.

- [ ] **Step 4: Create the first migration**

Create tables with these required columns and constraints:

```sql
create table users (
  id uuid primary key,
  mobile_number varchar(10) not null unique,
  role varchar(32) not null check (role in ('CITIZEN', 'REGISTRAR')),
  created_at timestamptz not null default now()
);

create sequence application_number_seq start with 1001;

create table marriage_applications (
  id uuid primary key,
  application_number varchar(32) not null unique,
  owner_id uuid not null references users(id),
  status varchar(32) not null,
  payload jsonb not null,
  version bigint not null default 0,
  created_at timestamptz not null,
  updated_at timestamptz not null
);

create table application_history (
  id bigserial primary key,
  application_id uuid not null references marriage_applications(id) on delete cascade,
  from_status varchar(32),
  to_status varchar(32) not null,
  comment text not null,
  actor_id uuid not null references users(id),
  actor_role varchar(32) not null,
  occurred_at timestamptz not null
);

create table certificates (
  id uuid primary key,
  application_id uuid not null unique references marriage_applications(id),
  certificate_number varchar(64) not null unique,
  verification_code varchar(32) not null unique,
  generated_at timestamptz not null,
  draft boolean not null
);
```

- [ ] **Step 5: Make PostgreSQL the default and test datasource**

Set the main default URL to `jdbc:postgresql://localhost:5432/auto_marriage`, retain the existing `DB_URL`, `DB_USER`, and `DB_PASSWORD` overrides, and enable Flyway. Replace H2 test configuration with properties supplied solely by `PostgresIntegrationTest`.

- [ ] **Step 6: Move API tests onto the shared PostgreSQL base and run them**

Make `AuthApiTest` and `EndToEndApiTest` extend `PostgresIntegrationTest`. Run:

```powershell
.\backend\mvnw.cmd -f backend\pom.xml test
```

Expected: PASS, with Flyway reporting migration version `1` and all existing API assertions green.

- [ ] **Step 7: Commit the harness and migration**

```powershell
git add backend/pom.xml backend/src/main/resources backend/src/test
git commit -m "test: establish PostgreSQL integration harness"
```

### Task 2: Define typed persistence records and repository ports

**Files:**

- Create: `backend/src/main/java/com/automarriage/persistence/UserRecord.java`
- Create: `backend/src/main/java/com/automarriage/persistence/ApplicationRecord.java`
- Create: `backend/src/main/java/com/automarriage/persistence/CertificateRecord.java`
- Create: `backend/src/main/java/com/automarriage/persistence/UserRepository.java`
- Create: `backend/src/main/java/com/automarriage/persistence/ApplicationRepository.java`
- Create: `backend/src/main/java/com/automarriage/persistence/CertificateRepository.java`
- Create: `backend/src/test/java/com/automarriage/persistence/RepositoryContractTest.java`

**Interfaces:**

- Produces: `UserRepository.findOrCreateCitizen(String mobileNumber)`, `findByMobileNumber(String)`, and `seedRegistrar(String)`.
- Produces: `ApplicationRepository.create(...)`, `findById(UUID)`, `findByOwner(UUID)`, `findRegistrarQueue()`, `updatePayload(...)`, and `transition(...)`.
- Produces: `CertificateRepository.createDraft(UUID applicationId)` plus lookup by application and verification code.

- [ ] **Step 1: Write compile-time repository contract tests**

Create a test that declares minimal in-memory fakes implementing all three interfaces and asserts record construction. Use these exact record signatures:

```java
public record UserRecord(UUID id, String mobileNumber, String role) {}

public record ApplicationRecord(
    UUID id, String applicationNumber, UUID ownerId, String status,
    Map<String, Object> payload, long version, Instant createdAt,
    Instant updatedAt, List<Map<String, Object>> history) {}

public record CertificateRecord(
    UUID id, UUID applicationId, String certificateNumber,
    String verificationCode, Instant generatedAt, boolean draft) {}
```

- [ ] **Step 2: Run the contract test and verify compilation fails**

```powershell
.\backend\mvnw.cmd -f backend\pom.xml -Dtest=RepositoryContractTest test
```

Expected: FAIL because the persistence records and ports do not exist.

- [ ] **Step 3: Add the records and ports with explicit signatures**

Use `Optional` for lookup misses. Define `transition(UUID id, long expectedVersion, String from, String to, String comment, UserRecord actor, Instant occurredAt)` to return the updated record and throw a dedicated `StaleApplicationVersionException` when the update count is zero.

- [ ] **Step 4: Run the contract test**

```powershell
.\backend\mvnw.cmd -f backend\pom.xml -Dtest=RepositoryContractTest test
```

Expected: PASS.

- [ ] **Step 5: Commit the persistence ports**

```powershell
git add backend/src/main/java/com/automarriage/persistence backend/src/test/java/com/automarriage/persistence
git commit -m "refactor: define persistence ports"
```

### Task 3: Implement JDBC user persistence while keeping tokens in memory

**Files:**

- Create: `backend/src/main/java/com/automarriage/persistence/JdbcUserRepository.java`
- Create: `backend/src/test/java/com/automarriage/persistence/JdbcUserRepositoryTest.java`
- Modify: `backend/src/main/java/com/automarriage/Store.java`

**Interfaces:**

- Consumes: `UserRepository` and `UserRecord` from Task 2.
- Produces: persistent registrar and citizen identities; `Store.User` remains the controller-facing representation during this slice.

- [ ] **Step 1: Write failing JDBC repository tests**

Cover these behaviors against PostgreSQL:

```java
assertThat(repository.seedRegistrar("9000000000").role()).isEqualTo("REGISTRAR");
assertThat(repository.seedRegistrar("9000000000").id())
    .isEqualTo(repository.seedRegistrar("9000000000").id());
assertThat(repository.findOrCreateCitizen("9876543210").role()).isEqualTo("CITIZEN");
assertThat(repository.findOrCreateCitizen("9876543210").id())
    .isEqualTo(repository.findOrCreateCitizen("9876543210").id());
```

- [ ] **Step 2: Run the focused test and verify it fails**

```powershell
.\backend\mvnw.cmd -f backend\pom.xml -Dtest=JdbcUserRepositoryTest test
```

Expected: FAIL because `JdbcUserRepository` does not exist.

- [ ] **Step 3: Implement atomic find-or-create behavior**

Use `insert ... on conflict (mobile_number) do update set mobile_number=excluded.mobile_number returning id, mobile_number, role`. Keep registrar seeding explicit and reject attempts to overwrite an existing role.

- [ ] **Step 4: Inject `UserRepository` into `Store`**

Replace the `users` map and constructor seeding with the repository. Keep `tokens` as `ConcurrentHashMap<String, UUID>` and resolve authenticated users by persisted ID/mobile. Do not add refresh tokens, token persistence, expiry, or production OTP logic in this task.

- [ ] **Step 5: Run user and authentication tests**

```powershell
.\backend\mvnw.cmd -f backend\pom.xml -Dtest=JdbcUserRepositoryTest,AuthApiTest test
```

Expected: PASS; repeated login returns the same persisted user identity, while tokens remain process-local.

- [ ] **Step 6: Commit persistent users**

```powershell
git add backend/src/main/java/com/automarriage backend/src/test/java/com/automarriage/persistence
git commit -m "feat: persist prototype users"
```

### Task 4: Implement application and history persistence

**Files:**

- Create: `backend/src/main/java/com/automarriage/persistence/JdbcApplicationRepository.java`
- Create: `backend/src/test/java/com/automarriage/persistence/JdbcApplicationRepositoryTest.java`
- Modify: `backend/src/main/java/com/automarriage/Store.java`
- Modify: `backend/src/main/java/com/automarriage/ApiController.java`

**Interfaces:**

- Consumes: `ApplicationRepository`, `ApplicationRecord`, `UserRecord`, Jackson `ObjectMapper`, and the V1 schema.
- Produces: transactionally persisted create, update, list, queue, submission, correction, rejection, and approval state.

- [ ] **Step 1: Write failing application repository tests**

Test that create assigns `MAR-1001`, JSON payload round-trips, history begins with `DRAFT`, owner queries isolate citizens, registrar queue excludes drafts, and a transition atomically changes status and appends history.

- [ ] **Step 2: Add the stale-version test before implementation**

```java
var created = repository.create(owner, Map.of("brideName", "Anita"), now);
repository.updatePayload(created.id(), created.version(), Map.of("brideName", "Anita Rao"), now.plusSeconds(1));
assertThatThrownBy(() -> repository.updatePayload(
    created.id(), created.version(), Map.of("brideName", "Stale"), now.plusSeconds(2)))
    .isInstanceOf(StaleApplicationVersionException.class);
```

- [ ] **Step 3: Run tests and verify the adapter is missing**

```powershell
.\backend\mvnw.cmd -f backend\pom.xml -Dtest=JdbcApplicationRepositoryTest test
```

Expected: FAIL because `JdbcApplicationRepository` is not implemented.

- [ ] **Step 4: Implement JSONB mapping and transactional writes**

Serialize only citizen-editable payload into `payload`; never duplicate `id`, `ownerId`, `status`, `history`, `applicationNumber`, timestamps, or `version` inside JSON. Use `update ... where id=? and version=?` followed by `version=version+1`. Insert history in the same `@Transactional` method as create or transition.

- [ ] **Step 5: Refactor `Store` to repository-backed application behavior**

Keep validation and authorization behavior in `Store`. Convert `ApplicationRecord` to the existing response map with these server fields: `id`, `applicationNumber`, `ownerId`, `status`, `history`, `createdAt`, `updatedAt`, and `version`. Route controller PUT through a new `Store.update(User user, String id, Map<String,Object> body)` method rather than mutating a returned map.

- [ ] **Step 6: Map stale writes to HTTP 409**

Catch `StaleApplicationVersionException` in `Store` or `ApiErrors` and return `409 CONFLICT` with message `Application was modified by another request`.

- [ ] **Step 7: Run repository and API workflow tests**

```powershell
.\backend\mvnw.cmd -f backend\pom.xml -Dtest=JdbcApplicationRepositoryTest,EndToEndApiTest test
```

Expected: PASS with the same endpoint behavior backed by PostgreSQL.

- [ ] **Step 8: Commit application persistence**

```powershell
git add backend/src/main/java/com/automarriage backend/src/test/java/com/automarriage/persistence
git commit -m "feat: persist marriage applications"
```

### Task 5: Implement certificate persistence and transactional approval

**Files:**

- Create: `backend/src/main/java/com/automarriage/persistence/JdbcCertificateRepository.java`
- Create: `backend/src/test/java/com/automarriage/persistence/JdbcCertificateRepositoryTest.java`
- Modify: `backend/src/main/java/com/automarriage/Store.java`

**Interfaces:**

- Consumes: `CertificateRepository`, `CertificateRecord`, and persisted application transitions.
- Produces: one durable draft certificate per approved application and lookup by application or verification code.

- [ ] **Step 1: Write failing certificate repository tests**

Assert that `createDraft(applicationId)` creates one row, a replay returns the same certificate, a second application receives a different number/code, and both lookup methods return the persisted row.

- [ ] **Step 2: Run tests and verify the adapter is missing**

```powershell
.\backend\mvnw.cmd -f backend\pom.xml -Dtest=JdbcCertificateRepositoryTest test
```

Expected: FAIL because the JDBC certificate adapter does not exist.

- [ ] **Step 3: Implement concurrency-safe draft creation**

Use a UUID primary key, database uniqueness on `application_id`, `certificate_number`, and `verification_code`, and `insert ... on conflict (application_id) do nothing`. On conflict, load and return the existing row. Keep the `DRAFT-CERT-` prefix to preserve prototype response behavior.

- [ ] **Step 4: Make approval and certificate creation one transaction**

Move the `SUBMITTED` → `APPROVED` transition and `createDraft` invocation into a single `@Transactional` `Store.decide(...)` path. A database error must roll back both state changes.

- [ ] **Step 5: Run certificate and end-to-end tests**

```powershell
.\backend\mvnw.cmd -f backend\pom.xml -Dtest=JdbcCertificateRepositoryTest,EndToEndApiTest test
```

Expected: PASS; public verification resolves the durable certificate.

- [ ] **Step 6: Commit certificate persistence**

```powershell
git add backend/src/main/java/com/automarriage backend/src/test/java/com/automarriage/persistence
git commit -m "feat: persist draft certificates"
```

### Task 6: Prove restart durability and optimistic API behavior

**Files:**

- Create: `backend/src/test/java/com/automarriage/PersistenceRestartTest.java`
- Create: `backend/src/test/java/com/automarriage/OptimisticUpdateApiTest.java`
- Modify: `backend/src/main/java/com/automarriage/ApiController.java`

**Interfaces:**

- Consumes: repository-backed `Store` and the response `version` field.
- Produces: executable evidence for AC-16.1 and AC-2.3 from the backend PRD.

- [ ] **Step 1: Write the restart durability test**

Create data through repositories or HTTP, close the first Spring application context without stopping PostgreSQL, start a second context against the same container, log in again, and assert the same user ID, application number/status/history, and certificate verification result are present.

- [ ] **Step 2: Run the restart test before final wiring**

```powershell
.\backend\mvnw.cmd -f backend\pom.xml -Dtest=PersistenceRestartTest test
```

Expected: FAIL if any domain state remains memory-only.

- [ ] **Step 3: Write an API stale-update test**

Read version `0`, perform one PUT with an `If-Match: "0"` header, then repeat a different PUT with the same header. Assert the first succeeds with version `1` and the second returns `409`.

- [ ] **Step 4: Require `If-Match` for application PUT**

Update only `PUT /api/applications/{id}` to parse a quoted long `If-Match` value and pass it to `Store.update`. Return `428 PRECONDITION_REQUIRED` when missing and `400 BAD_REQUEST` when malformed. Do not change other endpoint contracts in this slice.

- [ ] **Step 5: Run both behavioral tests**

```powershell
.\backend\mvnw.cmd -f backend\pom.xml -Dtest=PersistenceRestartTest,OptimisticUpdateApiTest test
```

Expected: PASS.

- [ ] **Step 6: Run the complete backend suite**

```powershell
.\backend\mvnw.cmd -f backend\pom.xml test
```

Expected: PASS with zero failures and zero errors.

- [ ] **Step 7: Commit durability and concurrency evidence**

```powershell
git add backend/src/main/java/com/automarriage/ApiController.java backend/src/test/java/com/automarriage
git commit -m "test: verify durable and optimistic application state"
```

### Task 7: Synchronize runtime and operator documentation

**Files:**

- Modify: `README.md`
- Modify: `docs/implementation/gaps.md`
- Create: `specs/dev-002-platform-foundation-persistence/test-plan-dev.md` only after the proposed `dev-002` follow-on ticket and its spec are approved.
- Modify: `docs/context.md` only through that follow-on workflow’s `/sdlc.sync` phase.

**Interfaces:**

- Consumes: verified migration, datasource, restart, and concurrency behavior from Tasks 1–6.
- Produces: accurate setup instructions, gap register, Dev-track evidence, and synchronized live context.

- [ ] **Step 1: Update local setup documentation**

Document that PostgreSQL must be available, Flyway runs at backend startup, `docker compose up --build -d` uses the persisted volume, and removing the named volume destroys local data. Keep the existing prototype-only legal disclaimer.

- [ ] **Step 2: Update the gap register**

Mark in-memory domain persistence resolved only after the restart test passes. Retain explicit gaps for in-memory bearer tokens, development OTP, production identity, object storage, OCR, signing, and government integrations.

- [ ] **Step 3: Record Dev-track type-to-test mappings**

Map each production adapter/service to its focused test, including:

| Production type | Test evidence |
|---|---|
| `JdbcUserRepository` | `JdbcUserRepositoryTest` |
| `JdbcApplicationRepository` | `JdbcApplicationRepositoryTest`, `PersistenceRestartTest` |
| `JdbcCertificateRepository` | `JdbcCertificateRepositoryTest`, `PersistenceRestartTest` |
| `Store` | `AuthApiTest`, `EndToEndApiTest` |
| `ApiController` optimistic PUT | `OptimisticUpdateApiTest` |

- [ ] **Step 4: Run verification commands and capture exact results**

```powershell
.\backend\mvnw.cmd -f backend\pom.xml test
docker compose config
git diff --check
```

Expected: Maven reports zero failures/errors, Compose configuration validates, and Git reports no whitespace errors.

- [ ] **Step 5: Commit synchronized documentation**

```powershell
git add README.md docs/implementation/gaps.md specs docs/context.md
git commit -m "docs: synchronize PostgreSQL persistence state"
```

## Plan self-review

- Spec coverage: focuses on AC-16.1 durable PostgreSQL state and AC-2.3 optimistic concurrency, while preserving related current behavior. Other platform ACs remain assigned to separate capability plans.
- Scope isolation: production OTP/session management, document storage, OCR, broader domain redesign, and legal-signing infrastructure are excluded.
- Type consistency: repository records and method names are defined before adapters and consumers use them.
- Test strategy: every production adapter has PostgreSQL-backed focused tests; restart and stale-update behavior have API-level evidence.
- Ticket assumption: `dev-002` is the proposed sequential follow-on ID; confirm it when starting the capability workflow and rename the path before execution if the tracker assigns a different ID.
