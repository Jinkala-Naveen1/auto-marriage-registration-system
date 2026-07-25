# Marriage Registration MVP Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Deliver a locally runnable Flutter and Spring Boot prototype for citizen submission, registrar decisions, and public draft-certificate verification.

**Architecture:** A Java 21 Spring Boot modular monolith owns authentication, persistence, uploads, workflow transitions, and certificate records. A Flutter Material 3 client uses role-based screens and a typed HTTP client. PostgreSQL and the backend run through Docker Compose.

**Tech Stack:** Java 21, Spring Boot 3.5, Maven, PostgreSQL 17, Flyway, JUnit 5, Testcontainers, Flutter, Dart, Riverpod, Dio, Docker Compose.

## Global Constraints

- Development OTP is exactly `123456`.
- Seeded registrar mobile number is exactly `9000000000`.
- Uploaded files are JPEG, PNG, or PDF and at most 10 MB.
- Approval creates a draft certificate only.
- The backend is the sole authority for roles, ownership, and workflow transitions.
- No unmasked Aadhaar number is stored as a structured field.

---

### Task 1: Backend Foundation and Authentication

**Files:**
- Create: `backend/pom.xml`
- Create: `backend/src/main/java/com/automarriage/Application.java`
- Create: `backend/src/main/java/com/automarriage/auth/*`
- Create: `backend/src/main/java/com/automarriage/common/*`
- Create: `backend/src/main/resources/application.yml`
- Create: `backend/src/main/resources/db/migration/V1__initial_schema.sql`
- Test: `backend/src/test/java/com/automarriage/auth/AuthApiTest.java`

**Interfaces:**
- Produces: `POST /api/auth/request-otp`, `POST /api/auth/verify-otp`, `GET /api/me`.
- Produces: bearer-token authentication and `CurrentUser`.

- [ ] **Step 1: Write the failing authentication integration test**

Test requests an OTP, verifies `123456`, asserts a citizen token for a new number, then authenticates `/api/me`; it also verifies registrar role for `9000000000`.

- [ ] **Step 2: Run the focused test and verify RED**

Run: `mvn -Dtest=AuthApiTest test`
Expected: compilation failure because authentication controllers do not exist.

- [ ] **Step 3: Implement minimal authentication**

Create user/token persistence, development OTP verification, bearer-token filter, role model, seeded registrar, and stable error responses.

- [ ] **Step 4: Run tests and verify GREEN**

Run: `mvn -Dtest=AuthApiTest test`
Expected: PASS.

- [ ] **Step 5: Commit**

Run: `git commit -m "feat: add prototype authentication"`.

### Task 2: Citizen Application Lifecycle

**Files:**
- Create: `backend/src/main/java/com/automarriage/registration/*`
- Create: `backend/src/main/java/com/automarriage/document/*`
- Create: `backend/src/test/java/com/automarriage/registration/CitizenApplicationApiTest.java`
- Modify: `backend/src/main/resources/db/migration/V1__initial_schema.sql`

**Interfaces:**
- Consumes: authenticated `CurrentUser`.
- Produces: citizen create, update, list, detail, upload, and submit endpoints.

- [ ] **Step 1: Write failing lifecycle tests**

Cover ownership, 18-year age checks, two witnesses, required document types, file type/size validation, and `DRAFT -> SUBMITTED`.

- [ ] **Step 2: Verify RED**

Run: `mvn -Dtest=CitizenApplicationApiTest test`
Expected: endpoint-not-found failures.

- [ ] **Step 3: Implement minimal citizen domain**

Create application, witness, document, and history persistence; local file storage; DTO validation; ownership checks; and submission rules.

- [ ] **Step 4: Verify GREEN**

Run: `mvn -Dtest=CitizenApplicationApiTest test`
Expected: PASS.

- [ ] **Step 5: Commit**

Run: `git commit -m "feat: add citizen application workflow"`.

### Task 3: Registrar Workflow and Draft Certificates

**Files:**
- Create: `backend/src/main/java/com/automarriage/registrar/*`
- Create: `backend/src/main/java/com/automarriage/certificate/*`
- Create: `backend/src/test/java/com/automarriage/registrar/RegistrarWorkflowApiTest.java`

**Interfaces:**
- Consumes: submitted applications and registrar role.
- Produces: registrar queue, correction, rejection, approval, certificate lookup, and public verification.

- [ ] **Step 1: Write failing registrar workflow tests**

Cover citizen forbidden access, correction reason requirement, resubmission, rejection, one-time approval, certificate numbering, and public verification.

- [ ] **Step 2: Verify RED**

Run: `mvn -Dtest=RegistrarWorkflowApiTest test`
Expected: endpoint-not-found failures.

- [ ] **Step 3: Implement minimal registrar and certificate services**

Implement role guards, status transitions, audit history, immutable draft-certificate creation, and verification-code lookup.

- [ ] **Step 4: Verify GREEN**

Run: `mvn test`
Expected: all backend tests PASS.

- [ ] **Step 5: Commit**

Run: `git commit -m "feat: add registrar decisions and draft certificates"`.

### Task 4: Flutter Client Foundation

**Files:**
- Create: `mobile-app/pubspec.yaml`
- Create: `mobile-app/lib/main.dart`
- Create: `mobile-app/lib/core/api_client.dart`
- Create: `mobile-app/lib/core/session.dart`
- Create: `mobile-app/lib/features/auth/*`
- Create: `mobile-app/test/auth_flow_test.dart`

**Interfaces:**
- Consumes: authentication and `/api/me` endpoints.
- Produces: persisted session state and role-based app routing.

- [ ] **Step 1: Write failing Flutter tests**

Test mobile-number validation, OTP verification state, citizen routing, registrar routing, loading, and API-error presentation.

- [ ] **Step 2: Verify RED**

Run: `flutter test test/auth_flow_test.dart`
Expected: compilation failure because app classes do not exist.

- [ ] **Step 3: Implement minimal Flutter shell**

Create Material 3 theme, API client, secure session abstraction, authentication screens, and role-aware home routing.

- [ ] **Step 4: Verify GREEN**

Run: `flutter test test/auth_flow_test.dart`
Expected: PASS.

- [ ] **Step 5: Commit**

Run: `git commit -m "feat: add Flutter authentication and role routing"`.

### Task 5: Citizen and Registrar Mobile Experiences

**Files:**
- Create: `mobile-app/lib/features/citizen/*`
- Create: `mobile-app/lib/features/registrar/*`
- Create: `mobile-app/lib/features/certificate/*`
- Create: `mobile-app/test/citizen_workflow_test.dart`
- Create: `mobile-app/test/registrar_workflow_test.dart`

**Interfaces:**
- Consumes: all application, registrar, and certificate endpoints.
- Produces: complete mobile workflow for both roles.

- [ ] **Step 1: Write failing widget and state tests**

Cover citizen dashboard, application form validation, document checklist, submit confirmation, timeline, registrar queue, correction dialog, approval, and certificate details.

- [ ] **Step 2: Verify RED**

Run: `flutter test`
Expected: missing-widget and missing-controller failures.

- [ ] **Step 3: Implement minimal role experiences**

Add typed DTOs, Riverpod controllers, citizen form/checklist/timeline, registrar queue/review/actions, and certificate presentation.

- [ ] **Step 4: Verify GREEN**

Run: `flutter test`
Expected: all Flutter tests PASS.

- [ ] **Step 5: Commit**

Run: `git commit -m "feat: add citizen and registrar mobile workflows"`.

### Task 6: Docker, Smoke Test, Documentation, and Verification

**Files:**
- Create: `backend/Dockerfile`
- Create: `docker-compose.yml`
- Create: `scripts/smoke-test.ps1`
- Modify: `.gitignore`
- Modify: `README.md`

**Interfaces:**
- Consumes: backend image, PostgreSQL, and complete API.
- Produces: reproducible local environment and end-to-end verification command.

- [ ] **Step 1: Write the smoke-test workflow**

The script must authenticate both roles, create a complete citizen application, upload four required files, submit, request correction, resubmit, approve, and verify the draft certificate.

- [ ] **Step 2: Run before environment implementation and verify RED**

Run: `powershell -File scripts/smoke-test.ps1`
Expected: connection failure because the Docker environment is absent.

- [ ] **Step 3: Implement Docker and operator documentation**

Add PostgreSQL health checks, backend configuration and volume, sample-file creation in the smoke script, prerequisites, credentials, commands, and legal limitations.

- [ ] **Step 4: Verify the entire system**

Run:

```text
mvn -f backend/pom.xml test
flutter test mobile-app
docker compose up --build -d
powershell -File scripts/smoke-test.ps1
docker compose down
git status --short
```

Expected: tests and smoke test PASS; Git shows only intended source changes.

- [ ] **Step 5: Commit**

Run: `git commit -m "chore: add local end-to-end environment"`.
