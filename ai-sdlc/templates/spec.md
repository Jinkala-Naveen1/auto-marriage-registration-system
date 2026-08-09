# Template: AI-spec (`spec.md`)

Use this template when running `/sdlc.spec` for a **greenfield** or **brownfield-enhancement** workflow.
For **bug** flows, use `ai-sdlc/templates/bug-report.md` instead.

Output path: `specs/<ticket-id>-<slug>/spec.md`

---

```markdown
# Spec: <ticket-id> — <short title>

status: draft          # Change to 'approved' after human review. Downstream phases hard-stop until approved.
type: <greenfield|brownfield-enhancement|bug>
ticket: <NOFD-XXXX>
opened: <YYYY-MM-DD>

## References
prd: <path to PRD in docs/requirements/>
solution-doc: <path to docs/proposals/... or none>
--tests: <qa|dev|both>
--threshold: <95>

## Scope

### Delivery slice
- **This ticket delivers:** <MVP cut — what ships when this ticket is done>
- **Hard dependencies:** <other `specs/<id>/` or none>
- **Enables later:** <downstream tickets / FAs this unblocks>
- **Persistence mode:** `flow-forward` (new capability) | `living-spec` (update existing capability docs in place)

### In scope
- <AC ID>: <statement>
- …

### Out of scope
- <item and reason>
- …

## Acceptance criteria

| AC ID | Statement | Status | Notes |
|-------|-----------|--------|-------|
| AC-1.1 | <description> | active | |
| AC-1.2 | <description> | active | |
| AC-2.1 | <description> | deferred | Deferred to <FA or ticket> |

## Impact flags
# Agent: set these based on your assessment. Downstream phases use these for conditional skip decisions.
no-structural-change: false   # true → /sdlc.design may be skipped
no-api-change: false          # true → /sdlc.contracts may be skipped

## Assumptions
- <assumption made where PRD was ambiguous>
- …

## Clarified decisions
# Populated by /sdlc.clarify. Keep question + answer together (never answer-only).
# | ID | Question | Decision |
# |----|----------|----------|
# | Q1 | <original question / options> | <answer + implication> |

## Open questions
# Agent: list anything that needs user input. Use /sdlc.clarify to resolve.
# When answered: move into Clarified decisions with Question + Decision; do not leave a second copy here.
- [ ] <question> — needed for: <which phase>
- …

## Out-of-scope items (explicit)
- <item>: <reason it is excluded>
- …
```
