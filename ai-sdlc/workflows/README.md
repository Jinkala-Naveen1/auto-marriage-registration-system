# Workflows — the SDLC journey

This directory contains the three **orchestrator workflows** that sequence the individual `/sdlc.*` commands from start to finish.

---

## The full SDLC journey

Every workflow — regardless of type — follows this pipeline. Steps marked **conditional** are skipped when the spec flags them as unnecessary; the agent states its reasoning and confirms with you before skipping.

```
You have:  a ticket + a PRD  (+ optional solution document in docs/proposals/)
                │
                ▼
        /sdlc.spec                 ← Synthesise AI-spec; HARD STOP for your approval
                │
         status: approved?
                │ YES
                ▼
        /sdlc.design               ← conditional: skipped if no-structural-change
                │
                ▼
        /sdlc.contracts            ← conditional: skipped if no-api-change
                │
                ▼
        /sdlc.test-plan            ← --tests=qa|dev|both (mandatory)
                │
                ▼
        /sdlc.plan                 ← Implementation plan (phases)
                │
                ▼
        /sdlc.tasks                ← Atomic task list (checked off during implement)
                │
                ▼
        /sdlc.implement            ← Code (+ Dev tests when --tests=dev|both; quality loop ≤3)
                │
                ▼
        /sdlc.verify               ← Build + quality gates
                │
                ▼
        /sdlc.sync                 ← docs/context.md + changelogs + gaps (MANDATORY)
                │
                ▼
           Done ✓
```

**Dev track:** `test-plan-dev.md` is created in `/sdlc.test-plan`; **`/sdlc.implement`** authors `src/test/` and refreshes Status. There is no mandatory post-implement Track B re-run.

**Utility commands** (invoke at any point):
- `/sdlc.clarify` — resolve open questions in any artifact
- `/sdlc.review` — re-score any stage on demand
- `/sdlc.converge` — check code vs spec alignment

---

## Three workflow types — same pipeline, different stage maps

| Workflow | Entrypoint | Use when | Typical skips |
|----------|------------|----------|---------------|
| [new.md](new.md) | `/workflows.new` | New functional area (greenfield) | None — all phases run |
| [enhance.md](enhance.md) | `/workflows.enhance` | Enhancement to existing feature (brownfield) | design and/or contracts if no structural/API change |
| [fix.md](fix.md) | `/workflows.fix` | Bug fix | design and contracts (usually) |

---

## Review gate — in every phase

Every `/sdlc.*` command self-scores its output against the upstream inputs. Default threshold: **95%**.

```
Score ≥ threshold → save review file → proceed
Score < threshold → auto-correct (max 3 rounds) → if still failing → ask you specific questions
                                                      (never assumes; never deviates from spec)
```

See `ai-sdlc/rules/review-gate.md` for full mechanics.

---

## Context / memory model

| File | Role | Updated by |
|------|------|-----------|
| `docs/context.md` | Live system state — agent reads this first on every command | `/sdlc.sync` at workflow end |
| `specs/<id>/context.md` | Per-ticket execution log — immutable when complete | Agent after each phase |

---

## Conditional skip behavior

For brownfield and bug workflows, the agent assesses `spec.md` impact flags:

```yaml
no-structural-change: true    # agent proposes to skip /sdlc.design
no-api-change: true           # agent proposes to skip /sdlc.contracts
```

Before any skip, the agent states its reasoning explicitly and asks for confirmation:
*"No structural change flagged. Proposing to skip /sdlc.design. Reason: [explanation]. Confirm? [Y/N]"*

---

## Living-spec vs flow-forward

Durable design under `docs/design/` is **capability-owned** (see `/sdlc.design`). Specs choose a persistence mode:

| Mode | When | What happens |
|------|------|--------------|
| `flow-forward` | New capability (first HLD/LLD pair) | Create capability docs once; ticket folder holds delta + research |
| `living-spec` | Enhancement of an existing capability | **Update the same** HLD/LLD/DB docs in place; ticket folder records what changed for this ticket |

Do **not** create parallel `*-hld.md` / `*-lld.md` per ticket. Record the mode in `specs/<id>/spec.md` (Delivery slice) and `specs/<id>/design.md`.

---

## How to re-enter mid-workflow

Each `/sdlc.*` command is independently invokable. If a later phase forces a change to an earlier artifact, re-enter that phase (`/sdlc.review --stage <phase>` then the phase command), then re-run all downstream phases through `/sdlc.sync`.

**Never skip `/sdlc.sync`.**
