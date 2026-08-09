# /sdlc.spec

Synthesise an AI-spec from a PRD and optional solution document. This is the **mandatory first phase** of every workflow. All downstream commands hard-stop until the spec is approved.

## Role

Produce a structured, reviewable `spec.md` that captures: scope, acceptance criteria, assumptions, open questions, and impact flags. The spec is the single source of truth for every subsequent phase.

## Hard stops

- None (this is the first command). If a spec already exists for the ticket, confirm whether to update or create a new one.

## Arguments

| Argument | Required | Description |
|----------|----------|-------------|
| `--ticket` | Required | Jira ticket ID (e.g. `NOFD-XXXX` placeholder in docs; use a real ID in runs) |
| `--name` | Required | Short **capability** slug (e.g. `household-enrollment`) — **no** `fa2-` / ticket prefix |
| `--tests` | Required | `qa` \| `dev` \| `both` — propagates to `/sdlc.test-plan` |
| `--threshold` | Optional | Review gate threshold (default: 95) |

## Inputs (read in this order)

1. `docs/context.md` — system state, behavior pins, active FA scope
2. Referenced PRD under `docs/requirements/`
3. Solution document under `docs/proposals/` (if provided)

## Process

1. Read `docs/context.md`.
2. Ask: *"Which PRD? (path or FA name)"* — wait for answer.
3. Ask: *"Any solution document in `docs/proposals/`? (optional — press Enter to skip)"*
4. Read the PRD. Extract AC inventory: AC ID, statement, status (active / deferred / unclear).
5. If a solution document is provided, read it and extract: technical approach, sequence flows, architectural constraints.
6. Determine spec type from PRD + context:
   - `greenfield` — FA not in `docs/context.md` active FAs
   - `brownfield-enhancement` — FA exists, scope is additive change
   - `bug` — use `ai-sdlc/templates/bug-report.md` scaffold; ask for repro + expected behaviour
7. Create `specs/<ticket>-<name>/` folder.
8. Create `specs/<ticket>-<name>/spec.md` using `ai-sdlc/templates/spec.md`. Include **Delivery slice** (MVP cut, hard deps, persistence mode: `flow-forward` | `living-spec`).
9. Create `specs/<ticket>-<name>/context.md` (initialized).
10. Run review gate against PRD ACs — see `ai-sdlc/rules/review-gate.md`.
11. Save `specs/<ticket>-<name>/review/spec-review.md`.
12. **HARD STOP:** *"spec.md created at `specs/<ticket>-<name>/spec.md`. Please review, correct any errors, and set `status: approved` to proceed to the next phase."*

## Outputs

| Artifact | Path |
|----------|------|
| AI-spec | `specs/<ticket>-<name>/spec.md` |
| Feature context (initialized) | `specs/<ticket>-<name>/context.md` |
| Review output | `specs/<ticket>-<name>/review/spec-review.md` |

## Review gate

Score the spec against the PRD ACs:
- Every active AC listed with an ID
- Scope (in / out) explicit; Delivery slice filled (MVP cut, deps, persistence mode)
- Assumptions and open questions called out — nothing silently resolved
- Impact flags set: `no-structural-change`, `no-api-change` (used by downstream phases)
- No content beyond the PRD/solution doc scope (no hallucinated features)

## Referenced rules

- `ai-sdlc/rules/review-gate.md`
- `ai-sdlc/rules/context-economy.md`
- `ai-sdlc/rules/context-sync.md`

## Template

- `ai-sdlc/templates/spec.md` (greenfield / brownfield)
- `ai-sdlc/templates/bug-report.md` (bug)

## Examples

### Greenfield
```
/sdlc.spec --ticket NOFD-XXXX --name household-enrollment --tests both
→ PRD: docs/requirements/functional-areas/FA2 - Household Enrollment.md
→ Solution doc: docs/proposals/household-enrollment-solution-notes.md
→ Creates: specs/NOFD-XXXX-household-enrollment/
```

### Brownfield enhancement
```
/sdlc.spec --ticket NOFD-XXXX --name discount-program-extend-enddate --tests qa
→ PRD: docs/requirements/functional-areas/FA1 - Discount program definition...md
→ User describes delta: "endDate should be optional for perpetual discounts"
→ spec.md type: brownfield-enhancement, impact-flags include db-schema-change, api-change
→ Creates: specs/NOFD-XXXX-discount-program-extend-enddate/
```

### Bug fix
```
/sdlc.spec --ticket NOFD-3042 --name fix-promo-overlap --tests qa
→ User pastes repro: "POST returns 500 when PAUSED discount overlaps"
→ Uses bug-report.md scaffold
→ spec.md type: bug, impact-flags: no-structural-change, no-api-change
→ Creates: specs/NOFD-3042-fix-promo-overlap/
```

## Next command

`/sdlc.design` (or skip if brownfield/bug with `no-structural-change: true`)
