# Template: Developer test plan

**Track:** `--tests=dev`  
**Home:** `specs/<ticket-id>-<slug>/test-plan-dev.md` (map) + `src/test/` (JUnit / Spring IT when enabled)  
**Primary axis:** production type under `src/main` → tests under `src/test`  
**Secondary:** AC / ticket / error-code cross-links (required, but not the driver)

> Do **not** write Dev cases from the PRD alone. Inventory changed (or new) production types first, then attach tests. ACs explain *why* the behaviour matters.

## Scope / FA

## Production types under test

List `src/main/...` types this change touches (controller, service, validator, repo, publisher, …).

| Production type (`src/main`) | Responsibility slice | Notes |
|------------------------------|----------------------|-------|
| e.g. `…validator.CreateDiscountValidator` | duplicate offer id | |

## Test map (type → tests)

| Production type | Test class / method (`src/test`) | Type | AC / ticket | Error code / operationId | Status |
|-----------------|----------------------------------|------|-------------|--------------------------|--------|
| `CreateDiscountValidator` | `CreateDiscountValidatorTest#rejectsDuplicateOfferId` | unit | AC-1.3 | `DUPLICATE_DISCOUNT_ID` | planned / deferred / done |

## `src/test/` layout

Mirror main packages, e.g.:

```text
src/test/java/go/next/orbit/discount/management/
  validator/CreateDiscountValidatorTest.java
  service/impl/DiscountServiceImplIT.java
  controller/DiscountControllerIT.java
```

## Environments

Local / CI (unit + IT). Prefer focused unit tests closest to the type; IT for persistence / HTTP / events.

## Entry / exit criteria

- Every new/changed production type in scope has ≥1 planned test **or** an explicit deferred gap
- Tests compile against and invoke real production types (no PRD-only ghost cases)
- Catalog error codes / OpenAPI `operationId`s asserted where relevant

## Risks / deferred items

If `docs/context.md` says Dev track is deferred, keep Status=`deferred`, keep this map aligned with `src/main`, and **do not** create test sources.
