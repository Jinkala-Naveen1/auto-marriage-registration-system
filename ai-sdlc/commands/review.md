# /sdlc.review

Re-evaluate any stage's output on demand. Useful after manual edits, to check before proceeding, or when re-entering the workflow.

## Role

Score a specific artifact against its source inputs and produce a review report. This is the same mechanism that runs automatically after each command — but invoked explicitly here.

## Hard stops

- None. Can run at any phase.

## Arguments

| Argument | Required | Description |
|----------|----------|-------------|
| `--ticket` | Required | Ticket ID |
| `--stage` | Required | Which stage to review: `spec`, `design`, `contracts`, `test-plan`, `plan`, `tasks`, `implement` |
| `--threshold` | Optional | Score threshold to evaluate against (default: 95) |

## Process

1. Read `specs/<id>/<stage>.md` (or the relevant artifact for `implement`: compare `src/` against `tasks.md`).
2. Read the upstream input(s) for that stage:
   - `spec` → PRD + solution doc
   - `design` → spec.md
   - `contracts` → spec.md + design.md
   - `test-plan` → spec.md + contracts
   - `plan` → spec.md + design.md
   - `tasks` → plan.md
   - `implement` → tasks.md + design.md
3. Score the artifact using `ai-sdlc/templates/review.md` scaffold.
4. Save updated `specs/<id>/review/<stage>-review.md`.
5. Report: score, items evaluated, deviations found, corrections made, questions to resolve.

## Example

```
/sdlc.review --ticket NOFD-XXXX --stage design
→ Reads: specs/NOFD-XXXX-household-enrollment/design.md
→ Compares against: spec.md (approved)
→ Score: 91% — 2 ACs not addressed in design
→ Saves: specs/.../review/design-review.md
→ "Design covers 18/20 ACs. Missing: FA2-AC-4.2 (error on duplicate enrollment), FA2-AC-5.1 (async notification). Proceed to fix or override?"
```

## Template

- `ai-sdlc/templates/review.md`

## Referenced rules

- `ai-sdlc/rules/review-gate.md`
