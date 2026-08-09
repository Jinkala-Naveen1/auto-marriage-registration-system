# Rule: Review gate

Every `/sdlc.*` command runs a review gate after producing output. This rule defines the mechanics.

## Scoring model

The agent scores the output artifact against its source inputs on a 0–100 scale:

| Source inputs per phase | Scored against |
|------------------------|----------------|
| `spec` | PRD ACs: every AC captured, scope explicit, assumptions listed |
| `design` | `spec.md` ACs: every AC addressed by a design decision |
| `contracts` | `spec.md` + `design.md`: every API/event/error needed is defined |
| `test-plan` | `spec.md` ACs: every active AC has a TC ID (QA); every production type has a map row (Dev) |
| `plan` | `spec.md` ACs: every AC addressable by at least one phase |
| `tasks` | `plan.md`: every plan phase decomposed into atomic tasks |
| `implement` | `tasks.md`: every non-deferred task completed; behavior pins honored; Swagger + OpenAPI in sync for non-health REST APIs |
| `verify` | Build + test status: compile clean, tests pass or deferred with reason |
| `sync` | `docs/context.md` + gaps + changelogs match shipped state (no stale “pending” when done) |
| `clarify` | Every open question answered or explicitly deferred with owner |

## Score formula (prescribed)

1. Build an **items evaluated** checklist from the phase’s “Scored against” row (one row per AC, decision, pin, or required artefact link — not vague themes).
2. Mark each item ✅ pass or ❌ fail with evidence (path / section). Partial credit only when the artefact explicitly documents deferral with owner/ticket (`deferred` / gap ID) — count as ✅.
3. **Score = round(passing ÷ total × 100)**.
4. Optional deductions (apply after the ratio, floor at 0):
   - **−5** invented scope beyond PRD/solution/clarify answers
   - **−5** contradiction with a `docs/context.md` behaviour pin
   - **−5** stale claim (e.g. “tests pending” when suite exists, or “TBD contracts” after `/sdlc.contracts`)
5. Record `score`, `result` (`PASS` if score ≥ threshold else `FAIL`), and the checklist in `specs/<id>/review/<stage>-review.md`.

Do **not** invent a score without a checklist. Do **not** mark items ✅ without evidence.

## Threshold

Default: **95%**. Override per-invocation with `--threshold <n>` (e.g. `--threshold 80`). The threshold set on a `/workflows.*` invocation propagates to all dependent phases unless overridden.

## Gate behavior

```
Generate output
    ↓
Score against source inputs (formula above)
    ↓
Score ≥ threshold?
  YES → save review file → proceed
  NO  → identify specific gaps
          ├─ Self-correctable (missing detail, internal inconsistency, wording)?
          │   → auto-correct and re-score (max 3 rounds)
          │   → if still failing after 3 rounds → surface to user
          └─ Requires user input (ambiguous requirement, contradictory AC, missing context)?
              → list specific questions (numbered, one per unknown)
              → STOP — do not assume or guess
              → wait for user input via /sdlc.clarify
              → re-run after input received
```

## Review file format

Use `ai-sdlc/templates/review.md` to produce review files at `specs/<id>/review/<stage>-review.md`.

The review file always written — regardless of pass or fail. A passing review includes score and evidence. A failing review includes score, gaps, corrections attempted, and questions asked.

## What the agent must NOT do

- Invent answers to ambiguous requirements to achieve a passing score
- Mark ACs "covered" without real evidence
- Skip the review gate to save tokens
- Retry more than 3 rounds before surfacing to user

## What "self-correctable" means

The agent may self-correct if the gap is:
- A missing section that can be derived from existing inputs (e.g. missing non-goals that are implied by spec scope)
- An internal inconsistency between two sections of the same artifact
- A formatting or structure issue

The agent must NOT self-correct if the gap is:
- An ambiguous requirement that could mean two different things
- A missing AC in the PRD that the agent would have to invent
- A behavioral decision that the user has not made
