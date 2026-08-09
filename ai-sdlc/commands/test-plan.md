# /sdlc.test-plan

Produce test design for the selected persona track(s). Uses the mandatory `--tests` argument captured at intake.

## Role

Create per-ticket test plans inside `specs/<id>/`. Two tracks serve distinct personas with different inputs and outputs:
- **QA / SDET** — AC-driven, black-box, reads PRD + contracts only
- **Developer** — code-coupled, white-box, maps `src/main` types → `src/test` tests

## Hard stops

- `specs/<id>/spec.md` must have `status: approved`.
- `--tests` argument must be `qa`, `dev`, or `both` — stop and ask once if missing.

## Arguments

| Argument | Required | Description |
|----------|----------|-------------|
| `--ticket` | Required | Ticket ID |
| `--tests` | Required | `qa` \| `dev` \| `both` |
| `--threshold` | Optional | Review gate threshold (default: 95) |

## Inputs

**QA track:** `specs/<id>/spec.md`, `docs/contracts/` (OpenAPI + error catalog)

**Dev track:** `specs/<id>/spec.md`, `specs/<id>/design.md`, `docs/contracts/`, `src/main/` (required when authoring; if code not written yet, list expected types from design and mark `planned`)

## Process

### Step 0 — Confirm track
Echo the `--tests` value and which subflow(s) will run. Wait for brief user confirmation, then proceed.

### Track A — QA / SDET (`qa` or `both`)

1. Use template `ai-sdlc/templates/test-plan-qa.md`.
2. For each in-scope AC from `spec.md`: assign `TC-QA-<n>` ID, define suite outline, include manual/exploratory coverage as needed.
3. Prefer ≥1 contract-oriented test per distinct 422 validation code (from error catalog / OpenAPI, not LLD).
4. Create `specs/<id>/test-plan-qa.md`.
5. Update `docs/test/qa/coverage.md` — add this ticket's ACs and TC IDs.
6. Do **not** touch `specs/<id>/test-plan-dev.md` in this subflow.

### Track B — Developer (`dev` or `both`)

**Driver: production types in `src/main` → tests in `src/test`.** ACs and ticket refs are required cross-links, not the primary list.

1. Use template `ai-sdlc/templates/test-plan-dev.md`.
2. Inventory new/changed production types for this ticket (controller, service, validator, repo, publisher, …) — from design / expected types if code not written yet.
3. For each production type: add rows in the **type → test map** with: intended test class/method, test type (unit / IT / contract), AC ref, error code / `operationId` where relevant.
4. **Ordering with `/sdlc.implement`:**
   - Create `specs/<id>/test-plan-dev.md` **once** in this phase. Mark tests `Status: planned` when code is not written yet.
   - **`/sdlc.implement` owns** authoring `src/test/`, flipping Status to `done`/`deferred`, and adding newly discovered types — **do not** require the user to re-run `/sdlc.test-plan --tests=dev` after implement.
   - Re-enter this command only for repair / expansion when the human asks (not as a mandatory workflow step).
5. Do **not** read or rewrite `specs/<id>/test-plan-qa.md` unless `--tests=both` and syncing IDs is explicitly needed.
6. Create `specs/<id>/test-plan-dev.md`.

## Outputs

| Artifact | Path |
|----------|------|
| QA test plan | `specs/<id>/test-plan-qa.md` |
| Dev test notes | `specs/<id>/test-plan-dev.md` |
| Coverage matrix (updated) | `docs/test/qa/coverage.md` |
| JUnit/IT tests (dev, when enabled) | `src/test/java/…` |

## Review gate

- QA: all active ACs have planned TC IDs; contract-oriented cases present
- Dev: all in-scope production types have a map row; tests invoke real types (not stubs of types not yet in `src/main`)
- Deferred work explicit (not silent)

## Referenced rules

- `ai-sdlc/rules/review-gate.md`
- `ai-sdlc/rules/traceability.md`
- `ai-sdlc/rules/docs-sync.md`

## Templates

- `ai-sdlc/templates/test-plan-qa.md`
- `ai-sdlc/templates/test-plan-dev.md`

## Examples

### New feature, both tracks
```
/sdlc.test-plan --ticket NOFD-XXXX --tests both
QA: creates specs/NOFD-XXXX-household-enrollment/test-plan-qa.md
    updates docs/test/qa/coverage.md
Dev: creates specs/NOFD-XXXX-household-enrollment/test-plan-dev.md
     (Status: planned — code not written yet; **/sdlc.implement** authors tests + refreshes Status)
```

### Enhancement, QA only
```
/sdlc.test-plan --ticket NOFD-XXXX --tests qa
→ Creates specs/NOFD-XXXX-discount-program-extend-enddate/test-plan-qa.md (regression + new ACs)
→ Updates docs/test/qa/coverage.md
```

### Bug fix, QA regression
```
/sdlc.test-plan --ticket NOFD-3042 --tests qa
→ Creates specs/NOFD-3042-fix-promo-overlap/test-plan-qa.md
  Focused: RC-001 overlap with PAUSED → 409 DISCOUNT_OVERLAP
```

## Next command

`/sdlc.plan`
