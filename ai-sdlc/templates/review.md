# Template: Review gate output

Use this template when producing review files. Every `/sdlc.*` command saves a review file at `specs/<id>/review/<stage>-review.md`.

---

```markdown
# Review: <stage> — <ticket-id>-<slug>

date: <YYYY-MM-DD>
stage: <spec|design|contracts|test-plan|plan|tasks|implement|verify>
threshold: <95>
score: <0–100>
result: <PASS|FAIL>
rounds: <1–3>

## Items evaluated

| # | Item | Source | Status | Notes |
|---|------|--------|--------|-------|
| 1 | <AC-1.1 captured in spec> | PRD section 2.1 | ✅ | |
| 2 | <AC-1.2 captured in spec> | PRD section 2.2 | ✅ | |
| 3 | <AC-3.5 missing from spec> | PRD section 4.1 | ❌ | Not found in spec scope |

## Score breakdown

Total items: <n>
Passing: <n>
Score: <passing/total × 100>%

## Corrections made (self-correction rounds)

Round 1: <what was fixed>
Round 2: <what was fixed, if applicable>

## Deviations (below threshold)

- <specific gap with evidence>
- …

## Questions requiring user input

# Only populated when the gap cannot be self-corrected.
1. <specific question — not vague>
2. …

## Decision

<PASS: proceeding to next phase>
OR
<FAIL after <n> rounds: questions raised above require user input via /sdlc.clarify>
```
