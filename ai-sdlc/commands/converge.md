# /sdlc.converge

Check alignment between the current codebase and the spec/contracts. Surface divergences.

## Role

At any point — especially for brownfield work or after time has passed — compare what's in `src/` against the spec and contracts, and produce a divergence report. This is a read-only analysis; it does not modify code.

## Hard stops

- None. Can run independently (no active spec required).

## Arguments

| Argument | Required | Description |
|----------|----------|-------------|
| `--ticket` | Optional | Scope to a specific spec. Omit for a full-service convergence check. |
| `--scope` | Optional | Narrow to a layer: `api`, `events`, `behavior`, `tests`. Omit for all. |

## Inputs

1. `docs/context.md` — expected system state
2. `specs/<id>/spec.md` (if `--ticket` provided)
3. OpenAPI YAML — `docs/contracts/apis/public/API_Spec.yaml` and/or `docs/contracts/apis/internal/API_Spec.yaml` (whichever exist)
4. `src/main/java/` (relevant packages)
5. `src/test/java/` (to assess test coverage gaps)

## Process

1. Read inputs.
2. For each scoped area, compare implementation against contract/spec:
   - **API**: do controller paths + operationIds match the correct OpenAPI file (public vs internal) exactly? Are Swagger annotations in sync with YAML (except health/ops)?
   - **Behavior**: do behavior pins in `docs/context.md` match the code? (EXPIRED derivation, idempotency, overlap check, etc.)
   - **Events**: do published event payloads match `Event_Spec.yaml` field names?
   - **Tests**: do `src/test/` classes cover the production types in scope?
3. Categorize findings: `drift` (code diverges from spec), `gap` (spec behavior not implemented), `stale-doc` (docs describe behavior code doesn't have).
4. Output a divergence report.
5. For `stale-doc` findings: optionally propose doc corrections (does not auto-apply).
6. For `gap` / `drift` findings: recommend which `/sdlc.*` command to run to resolve.

## Outputs

| Artifact | Path |
|----------|------|
| Divergence report | `specs/<id>/review/converge-report.md` (if `--ticket`) or printed to chat |

## Example

```
/sdlc.converge --scope api
→ Comparing src/ controller against docs/contracts/apis/public/API_Spec.yaml (and internal/ if present)
→ Drift: PUT /discounts/{id} — operationId in code is 'update' but OpenAPI says 'updateDiscount'
→ Gap: POST /discounts — idempotency header not validated (docs/context.md behavior pin)
→ Recommendation: /sdlc.implement --ticket <fix-ticket> to correct drift; or raise new spec
```

## Template

- `ai-sdlc/templates/review.md`
