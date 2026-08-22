# Test strategy — Discount Management

> **This document describes HOW we test.** Per-ticket test plans live in `specs/<id>/test-plan-qa.md` and `specs/<id>/test-plan-dev.md`, created by `/sdlc.test-plan`.

---

## Philosophy

- Tests verify behavior, not implementation details
- Test plans are spec-driven: every active AC must have a planned TC
- Dev tests are code-coupled: they map production types in `src/main` to tests in `src/test`
- QA tests are black-box: they read PRD ACs and contracts only, not source code

---

## Test layers

| Layer | Owner | Tools | Scope |
|-------|-------|-------|-------|
| Unit | Developer | JUnit 5, AssertJ, Mockito | Single class: validators, mappers, service logic |
| Integration | Developer | Spring Boot Test, Testcontainers PostgreSQL, MockMvc | Repository + real schema, controllers, restart and transaction behavior |
| Contract | Developer | Spring MVC Test + OpenAPI validation | API surface matches `docs/contracts/apis/public/API_Spec.yaml` (and `internal/` when present); Swagger annotations stay in sync |
| QA / SDET | QA team | Framework-agnostic plans → TestNG (future) | AC-driven, black-box, based on PRD + contracts |
| E2E workflow | Developer | MockMvc + Testcontainers PostgreSQL | Complete citizen/registrar/certificate flows without external production services |

---

## Coverage targets

| Layer | Target |
|-------|--------|
| Service / validator / mapper | 80% line coverage |
| Controller (integration) | All public API paths with at least one happy-path + one error-path test |
| Repository | All custom queries tested against real DB schema |

---

## Persona tracks

Two tracks serve distinct personas. Both are controlled by the mandatory `--tests=qa|dev|both` argument on every workflow.

### QA / SDET track
- **Driver:** PRD acceptance criteria + contracts (OpenAPI + error catalog)
- **Does not require:** design docs, LLD, or Java source code
- **Output:** `specs/<id>/test-plan-qa.md` — AC→TC mapping, suite outline, manual/exploratory coverage
- **Cross-spec matrix:** `docs/test/qa/coverage.md` (aggregated, agent-maintained)
- **Template:** `ai-sdlc/templates/test-plan-qa.md`

### Developer track
- **Driver:** Production types in `src/main` → tests in `src/test` (code-coupled)
- **ACs are cross-links** — not the primary driver
- **Output:** `specs/<id>/test-plan-dev.md` + JUnit/IT tests under `src/test/`
- **Timing:** `test-plan-dev.md` authored once in `/sdlc.test-plan` (Status `planned` as needed); **`/sdlc.implement`** authors/updates `src/test/`, flips Status, and adds newly discovered types (no mandatory post-implement Track B re-run)
- **Template:** `ai-sdlc/templates/test-plan-dev.md`
- **FA-1 status:** **Active** — see `docs/context.md` (127 unit/MockMvc green; GAP-008 IT/Utils remainder)

---

## `src/test/` layout

Mirror `src/main/` package structure:

```
src/test/java/go/next/orbit/discount/management/
  controller/DiscountControllerIT.java
  service/impl/DiscountServiceImplTest.java
  validator/CreateDiscountValidatorTest.java
  repository/DiscountRepositoryTest.java
  mapper/DiscountMapperTest.java
  event/EventPublisherTest.java
```

---

## CI integration

Tests run as part of Maven build in `ci.Jenkinsfile`. Format gate (Spotless) must pass before tests.

---

## Traceability

All AC→TC mappings are aggregated in `docs/test/qa/coverage.md`. See `ai-sdlc/rules/traceability.md` for full chain requirements.
