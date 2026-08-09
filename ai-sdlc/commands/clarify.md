# /sdlc.clarify

Resolve open questions in any artifact at any phase. Invoke whenever unresolved questions are blocking progress or when the spec/design contains items marked `open`.

## Role

Surface a list of specific unresolved questions, collect user answers, update the current artifact, and re-run the review gate. Never assume or guess — always ask.

## Hard stops

- None. Can run at any phase.

## Arguments

| Argument | Required | Description |
|----------|----------|-------------|
| `--ticket` | Required | Ticket ID |
| `--artifact` | Optional | Which artifact to clarify (`spec`, `design`, `plan`, etc.). Defaults to the most recent artifact with open questions. |

## Process

1. Read `specs/<id>/<artifact>.md` (or the most recent artifact).
2. Collect all items under `## Open questions` (and any item marked `open`, `unclear`, or `?`).
3. Present them as a numbered list to the user — one question at a time or as a batch, agent's choice based on complexity.
4. For each answered item:
   - **Move** it from `## Open questions` into `## Clarified decisions` (create the section if missing).
   - Record **question + answer together** in the same row/entry — never answer-only. Preserve the original stem, options, and why it was open.
   - Apply the decision into scope / ACs / assumptions / out-of-scope as needed.
5. Leave `## Open questions` with only still-unresolved items, or `_None remaining._` when empty. Do not keep a second copy of resolved questions elsewhere.
6. Re-run the review gate for the updated artifact.
7. If any new open questions surface during the update, repeat.

## Clarified decisions format

Use a table (preferred) or equivalent structured list:

| ID | Question | Decision |
|----|----------|----------|
| Q1 | \<original question text, including options if any\> | \<user answer + implication for this artifact\> |

Rules:
- **Question column** = the questionnaire text that was asked (verbatim or lightly cleaned; keep options a/b/c).
- **Decision column** = the user's answer and how it constrains the artifact.
- Do not drop the question after answering — future readers must understand `Q1 → (a)` without the chat transcript.
- Optional: add a one-line header under the section, e.g. `from /sdlc.clarify <date>`.

## When to use

- After `/sdlc.spec`: open questions surfaced from PRD gaps
- After `/sdlc.design`: architectural choices that need user input
- Mid-workflow: when the review gate fails due to user-input-required gaps
- Any time: when you want to resolve ambiguity before proceeding

## Referenced rules

- `ai-sdlc/rules/review-gate.md`

## Example

```
/sdlc.clarify --ticket NOFD-XXXX --artifact spec
→ "Open questions in spec.md:
   Q1: FA2-AC-2.3 — should enrollment be reversible? PRD is ambiguous.
   Q2: FA2-AC-3.1 — what is the maximum household size?
   Please answer each:"
→ User answers → each Q moves to Clarified decisions with Question + Decision columns
→ Open questions = _None remaining._
→ review gate re-runs
```
