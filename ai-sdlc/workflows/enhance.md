# Workflow: /workflows.enhance

**Use when:** Adding to or changing an existing functional area (brownfield). The FA exists in `docs/context.md` with `status: Implemented`.


---

## Inputs

| Input | Required | Notes |
|-------|----------|-------|
| `--ticket` | Required | Jira ticket ID |
| `--name` | Required | Short slug describing the change (e.g. `discount-program-extend-enddate`) — **no** `fa1-` / FA prefix |
| `--tests` | Required | `qa` \| `dev` \| `both` |
| `--threshold` | Optional | Default: 95 |
| PRD (or delta description) | Required | PRD path + description of what changes |
| Solution document | Optional | Path under `docs/proposals/` |

---

## Stage sequence

Design and contracts phases are **conditional** — the agent reads spec impact flags and confirms skips with you.

| Phase | Command | Condition | Output |
|-------|---------|-----------|--------|
| 1 | `/sdlc.spec` | Always | `specs/<id>/spec.md` — **DELTA only** (what changes, not full rewrite). HARD STOP for approval. |
| 2 | `/sdlc.design` | `no-structural-change: false` | `specs/<id>/design.md` + updates to `docs/design/` |
| 3 | `/sdlc.contracts` | `no-api-change: false` | `specs/<id>/contracts.md` + updates to `docs/contracts/` |
| 4 | `/sdlc.test-plan` | Always | QA and/or Dev plans per `--tests` |
| 5 | `/sdlc.plan` | Always | `specs/<id>/plan.md` |
| 6 | `/sdlc.tasks` | Always | `specs/<id>/tasks.md` |
| 7 | `/sdlc.implement` | Always | `src/…`; if `--tests=dev\|both` also Dev tests + `test-plan-dev.md` Status (loop ≤3) |
| 8 | `/sdlc.verify` | Always | `specs/<id>/review/verify-review.md` |
| 9 | `/sdlc.sync` | **Always — mandatory** | `docs/context.md` updated |

**Note:** No mandatory post-implement Track B — implement owns Dev-track tests when `--tests=dev|both`.

---

## Delta spec — brownfield rule

`spec.md` for an enhancement describes **only what changes** from the current state in `docs/context.md`. It does not reproduce the full FA-1 spec. Include:
- What ACs are new or modified
- What components are affected
- Impact flags: `no-structural-change`, `no-api-change`

---

## Conditional skip behavior

After spec approval, for each conditional phase:

> *"Spec flags `no-structural-change: true`. Proposing to skip `/sdlc.design`. Reason: [explanation].  
> The enhancement only affects [field validation / service logic / etc.]. Confirm skip? [Y/N]"*

If you say **N**, the phase runs as normal.

---

## Agent checklist

- [ ] `docs/context.md` read at intake — confirm FA exists, understand current behavior pins
- [ ] Spec is a delta (not full rewrite); impact flags set
- [ ] Spec approved before any design/contracts work
- [ ] Conditional skips confirmed with user before proceeding
- [ ] Design/contracts files updated **in place** (not new files unless adding new FA component)
- [ ] `docs/context.md` updated at `/sdlc.sync`
- [ ] `/sdlc.sync` never skipped

---

## Example invocations

```
# Enhancement that changes DB schema and API surface
/workflows.enhance --ticket NOFD-XXXX --name discount-program-extend-enddate --tests qa

→ spec flags: db-schema-change, api-change → /sdlc.design and /sdlc.contracts run

# Enhancement that changes only validation logic
/workflows.enhance --ticket NOFD-XXXX --name discount-program-tighten-upc-validation --tests qa
→ spec flags: no-structural-change, no-api-change → both phases skipped after confirmation
```

---

## Rules honored

All `ai-sdlc/rules/`. Key: `review-gate.md` · `context-sync.md` · `docs-sync.md` · `traceability.md`
