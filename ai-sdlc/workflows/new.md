# Workflow: /workflows.new

**Use when:** Starting a new functional area (FA-2, FA-3, …) or a net-new feature with no existing implementation.


---

## Inputs

| Input | Required | Notes |
|-------|----------|-------|
| `--ticket` | Required | Jira ticket ID |
| `--name` | Required | Short **capability** slug (e.g. `household-enrollment`) — **no** `fa2-` / ticket prefix |
| `--tests` | Required | `qa` \| `dev` \| `both` — mandatory |
| `--threshold` | Optional | Review gate threshold (default: 95) |
| PRD | Required | Path under `docs/requirements/functional-areas/` |
| Solution document | Optional | Path under `docs/proposals/` |

---

## Stage sequence

All phases run for greenfield — no conditional skips.

| Phase | Command | Output |
|-------|---------|--------|
| 1 | `/sdlc.spec` | `specs/<id>/spec.md` (HARD STOP — approve before continuing) |
| 2 | `/sdlc.design` | `specs/<id>/design.md` + `docs/design/` |
| 3 | `/sdlc.contracts` | `specs/<id>/contracts.md` + `docs/contracts/` |
| 4 | `/sdlc.test-plan --tests=<value>` | QA and/or Dev plans per `--tests` (`test-plan-qa.md` / `test-plan-dev.md`) |
| 5 | `/sdlc.plan` | `specs/<id>/plan.md` |
| 6 | `/sdlc.tasks` | `specs/<id>/tasks.md` |
| 7 | `/sdlc.implement` | `src/main/…`; if `--tests=dev\|both` also `src/test/` + `test-plan-dev.md` Status (internal quality loop ≤3) |
| 8 | `/sdlc.verify` | `specs/<id>/review/verify-review.md` |
| 9 | `/sdlc.sync` | `docs/context.md` + changelogs (**mandatory**) |

**Note:** There is **no** mandatory post-implement `/sdlc.test-plan --tests=dev`. Implement owns Dev-track authorship when `--tests=dev|both`.

---

## Agent checklist

- [ ] `docs/context.md` read at intake — confirm FA not yet implemented
- [ ] `--tests` validated; value recorded in `specs/<id>/context.md`
- [ ] Spec approved by human before design phase starts
- [ ] Review gate run and recorded after every phase
- [ ] Dev tests coupled to written types (not PRD-only) when `--tests=dev|both` — authored in implement
- [ ] All contracts and error codes use same strings as Java `ErrorCodeMapper`
- [ ] `docs/context.md` updated at `/sdlc.sync` with new FA state
- [ ] `/sdlc.sync` never skipped

---

## Example invocation

```
/workflows.new --ticket NOFD-XXXX --name household-enrollment --tests both
```

---

## Rules honored

All `ai-sdlc/rules/`. Key: `review-gate.md` · `context-sync.md` · `docs-sync.md` · `traceability.md` · `coding-standards.md` · `security.md` · `local-audit.md`
