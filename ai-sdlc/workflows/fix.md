# Workflow: /workflows.fix

**Use when:** Fixing a confirmed bug — a deviation between expected and actual behavior.


---

## Inputs

| Input | Required | Notes |
|-------|----------|-------|
| `--ticket` | Required | Bug ticket ID |
| `--name` | Required | Short slug (e.g. `fix-promo-overlap`) |
| `--tests` | Required | `qa` \| `dev` \| `both` — regression tests mandatory |
| `--threshold` | Optional | Default: 95 |
| Bug description | Required | Repro steps + expected vs actual behavior. Paste inline or reference a bug report. |

---

## Stage sequence

Design and contracts phases are almost always skipped for bugs. The agent assesses and confirms.

| Phase | Command | Condition | Output |
|-------|---------|-----------|--------|
| 1 | `/sdlc.spec` | Always | `specs/<id>/spec.md` using bug-report scaffold. HARD STOP for approval. |
| 2 | `/sdlc.design` | Only if root cause is architectural | `specs/<id>/design.md` + `docs/design/` updates |
| 3 | `/sdlc.contracts` | Only if bug is API behavior (wrong response code, missing error) | `specs/<id>/contracts.md` |
| 4 | `/sdlc.test-plan` | Always — regression focus | QA and/or Dev plans per `--tests` |
| 5 | `/sdlc.plan` | Always | `specs/<id>/plan.md` (usually 1–2 phases) |
| 6 | `/sdlc.tasks` | Always | `specs/<id>/tasks.md` |
| 7 | `/sdlc.implement` | Always | Targeted fix; if `--tests=dev\|both` Dev regression tests + `test-plan-dev.md` (loop ≤3) |
| 8 | `/sdlc.verify` | Always | Must confirm bug is fixed |
| 9 | `/sdlc.sync` | **Always — mandatory** | `docs/context.md` + gaps updated |

**Note:** No mandatory post-implement Track B — implement owns Dev-track tests when `--tests=dev|both`.

---

## Bug spec — rules

Use `ai-sdlc/templates/bug-report.md`. The spec must contain:
- **Repro steps** — exact sequence that triggers the bug
- **Expected behavior** — what should happen (reference `docs/context.md` behavior pins)
- **Actual behavior** — what currently happens (with error / response)
- **Root cause** (if known or suspected)
- **Fix scope** — specific class/method to change
- **Regression AC** — e.g. `RC-001: overlap with PAUSED → 409`
- **Impact flags**: `no-structural-change: true`, `no-api-change: true` (most bugs)

---

## When to run design / contracts for a bug

| Trigger | Action |
|---------|--------|
| Root cause is wrong DB schema | Run `/sdlc.design` |
| Bug is a missing or wrong error code | Run `/sdlc.contracts` |
| Bug is wrong API response shape | Run `/sdlc.contracts` |
| Everything else (logic, query, validation) | Skip both — agent confirms with you |

---

## Agent checklist

- [ ] `docs/context.md` read at intake — check behavior pins (bug may contradict a pin)
- [ ] Repro steps, expected, actual, and regression AC all in spec.md
- [ ] Impact flags set; skips confirmed with user
- [ ] Regression test created on the failing production type (Dev track) or failing AC (QA track)
- [ ] Verify confirms the bug is fixed, regression test passes
- [ ] `docs/implementation/gaps.md` updated if bug was tracked there
- [ ] `/sdlc.sync` never skipped

---

## Example invocation

```
/workflows.fix --ticket NOFD-3042 --name fix-promo-overlap --tests qa
"POST /discounts returns 500 when a PAUSED discount overlaps. Expected: 409 DISCOUNT_OVERLAP."
→ spec flags: no-structural-change, no-api-change → design + contracts skipped after confirmation
→ Fix: update overlap query to include PAUSED in status filter
→ Regression: TC-QA-R001 overlap with PAUSED → 409
```

---

## Rules honored

All `ai-sdlc/rules/`. Key: `review-gate.md` · `context-sync.md` · `traceability.md` · `coding-standards.md`
