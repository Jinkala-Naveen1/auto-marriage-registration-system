# /sdlc.plan

Produce a phased implementation plan that bridges the approved spec and design to executable tasks.

## Role

Translate `specs/<id>/spec.md` and `specs/<id>/design.md` into a sequenced plan: what to build, in what order, with what dependencies. The plan is intentionally higher-level than `tasks.md` — it describes phases and their rationale, not individual file edits.

## Hard stops

- `specs/<id>/spec.md` must have `status: approved`.
- `specs/<id>/design.md` must exist (or skip was confirmed).

## Arguments

| Argument | Required | Description |
|----------|----------|-------------|
| `--ticket` | Required | Ticket ID |
| `--threshold` | Optional | Review gate threshold (default: 95) |

## Inputs (read in this order)

1. `docs/context.md` — package map, behavior pins, existing implementation state
2. `specs/<id>/spec.md`
3. `specs/<id>/design.md`
4. `specs/<id>/research.md` (if present)
5. OpenAPI YAML — `docs/contracts/apis/public/API_Spec.yaml` and/or `docs/contracts/apis/internal/API_Spec.yaml` (whichever exist) — for endpoint operationIds

## Process

1. Read inputs.
2. If `research.md` is missing and design was skipped, create a minimal `research.md` for any plan-level choices.
3. **Pins check (gate):** fill the Pins check table in `ai-sdlc/templates/plan.md` against `docs/context.md`. If FAIL → stop; clarify or ADR before continuing.
4. Group implementation work into logical phases (e.g. DB layer → service layer → controller → events → validation).
5. For each phase: state what it produces, what it depends on, and any risks or open questions.
6. Call out where `// TODO:` / `// MISSING:` markers are expected (gaps policy).
7. Create `specs/<id>/plan.md` using `ai-sdlc/templates/plan.md`.
8. Run review gate.

## Outputs

| Artifact | Path |
|----------|------|
| Implementation plan | `specs/<id>/plan.md` |

## Review gate

- Pins check is PASS
- All in-scope ACs from `spec.md` are addressed by at least one plan phase
- No phase invents behavior beyond spec scope
- Behavior pins from `docs/context.md` are acknowledged in relevant phases
- Dependencies between phases are clear

## Referenced rules

- `ai-sdlc/rules/review-gate.md`
- `ai-sdlc/rules/context-economy.md`

## Template

- `ai-sdlc/templates/plan.md`

## Examples

### Greenfield FA-2
```
/sdlc.plan --ticket NOFD-XXXX
→ Pins check PASS
→ Phase 1: Flyway migration — new enrollment tables
→ Phase 2: Entity + repository layer
→ Phase 3: Service layer (enrollment logic, overlap check)
→ Phase 4: Controller + validators
→ Phase 5: Event publishing
→ Phase 6: Sandbox auth wiring
```

### Bug fix
```
/sdlc.plan --ticket NOFD-3042
→ Pins check PASS (n/a for most pins)
→ Phase 1: Fix overlap query — add PAUSED to status filter
→ Phase 2: Regression test (if dev track enabled)
```

## Next command

`/sdlc.tasks`
