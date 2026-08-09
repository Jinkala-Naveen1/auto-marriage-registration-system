# /sdlc.tasks

Break the implementation plan into atomic, executable tasks with clear acceptance criteria.

## Role

Decompose `specs/<id>/plan.md` into a numbered task list where each task is independently executable, names the exact file(s) to change, and has a verifiable acceptance criterion. `/sdlc.implement` works through this list task by task.

## Hard stops

- `specs/<id>/plan.md` must exist.

## Arguments

| Argument | Required | Description |
|----------|----------|-------------|
| `--ticket` | Required | Ticket ID |
| `--threshold` | Optional | Review gate threshold (default: 95) |

## Inputs

1. `docs/context.md` — package map (for file paths)
2. `specs/<id>/plan.md`
3. `specs/<id>/design.md`
4. `specs/<id>/spec.md` — for AC grouping / MVP cut

## Process

1. Read inputs.
2. Define **MVP cut** vs deferred (from plan waves / delivery slice).
3. Group tasks by **user story or plan phase** (Priority P1/P2/…). Prefer MVP groups first.
4. For each group, create numbered tasks. Each task must have:
   - **What:** single, concrete change (one class, one method, one migration file)
   - **File(s):** exact path(s) relative to repo root
   - **Acceptance:** verifiable check (compiles, returns expected value, test passes)
   - **AC ref:** link to spec AC or bug regression ID
   - **Status:** `pending` (updated to `done` by `/sdlc.implement` as tasks complete)
5. When Dev track is active (`--tests=dev|both` or `docs/context.md`): add a **Tests for this group** subsection listing DT-ids to author (or link `test-plan-dev.md`).
6. Document **parallel opportunities** and **dependencies** between groups.
7. Gaps (out of scope per `docs/context.md`): create a deferred/gap task that adds the marker + gap register entry — no implementation.
8. Create `specs/<id>/tasks.md` using `ai-sdlc/templates/tasks.md`.
9. Run review gate.

## Outputs

| Artifact | Path |
|----------|------|
| Task list | `specs/<id>/tasks.md` |

## Review gate

- Every in-scope AC has at least one task
- Each task is atomic (one concern; prefer one primary file)
- File paths match the package map in `docs/context.md`
- MVP cut is explicit; deferred work is not mixed into P1 without a label
- Gap tasks documented for out-of-scope items

## Referenced rules

- `ai-sdlc/rules/review-gate.md`
- `ai-sdlc/rules/traceability.md`

## Template

- `ai-sdlc/templates/tasks.md`

## Example task format

```markdown
### US-1 / Phase A — Schema validation (Priority: P1) 🎯 MVP

| ID | Task | File(s) | Acceptance | AC ref | Status |
|----|------|---------|------------|--------|--------|
| T-01 | CreateDiscountValidator mandatory fields | `.../CreateDiscountValidator.java` | Missing field → REQUEST_VALIDATION_ERROR | AC-1.2 | pending |
```

## Next command

`/sdlc.implement`
