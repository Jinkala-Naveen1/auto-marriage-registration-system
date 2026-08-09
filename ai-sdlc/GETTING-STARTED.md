# AI SDLC — Getting started

**This is the only guide you need.** Everything else under `ai-sdlc/` is playbook detail agents load during a run.

| Priority | Rule |
|----------|------|
| **1. Accuracy** | Prefer the right docs over saving tokens. Wrong code is wasted spend. |
| **2. Economy** | Load what the *current phase* needs; do not dump the whole tree. |

---

## 1. What to run

### Workflow orchestrators (recommended starting point)

| Command | When | Required args |
|---------|------|---------------|
| `/workflows.new` | New feature / greenfield FA | `--ticket` · `--name` · `--tests=qa\|dev\|both` |
| `/workflows.enhance` | Enhancement to existing feature | `--ticket` · `--name` · `--tests=qa\|dev\|both` |
| `/workflows.fix` | Bug fix | `--ticket` · `--name` · `--tests=qa\|dev\|both` |

### Individual phase commands (re-entry / repair)

| Command | What it does |
|---------|-------------|
| `/sdlc.init` | Greenfield service scaffold (interactive; runnable health app) |
| `/sdlc.spec` | Synthesise AI-spec from PRD + optional solution doc |
| `/sdlc.clarify` | Resolve open questions in any artifact |
| `/sdlc.design` | Produce/update HLD + LLD + database design |
| `/sdlc.contracts` | Define/update public/internal OpenAPI + Swagger sync + events + error codes |
| `/sdlc.test-plan` | QA and/or developer test plans |
| `/sdlc.plan` | Phased implementation plan |
| `/sdlc.tasks` | Atomic task breakdown |
| `/sdlc.implement` | Code generation (+ Dev tests when `--tests=dev\|both`) |
| `/sdlc.verify` | Build + quality gate |
| `/sdlc.review` | Re-score any stage on demand |
| `/sdlc.sync` | Docs, changelogs, context sync (**always last**) |
| `/sdlc.converge` | Check code vs spec alignment |

| `--tests` | Persona | Output |
|-----------|---------|--------|
| `qa` | QA / SDET | `specs/<id>/test-plan-qa.md` (AC-driven, black-box) |
| `dev` | Developer | `specs/<id>/test-plan-dev.md` + `src/test/` (code-coupled) |
| `both` | Maintainer / full regen | Both tracks |

`--tests` is **mandatory** on `/workflows.*` and `/sdlc.test-plan`. If omitted, the agent stops and asks once (no default).

| Tool | How to invoke |
|------|--------------|
| **Cursor** | Chat → `/sdlc.init`, `/workflows.new`, or `/sdlc.<phase>` (from `.cursor/commands/`) |
| **Copilot** | Chat → `/sdlc.init`, `/workflows.new`, or `/sdlc.<phase>` (from `.github/prompts/*.prompt.md`) |
| **Any agent** | "Follow `ai-sdlc/workflows/new.md`" (+ args). Reads [`AGENTS.md`](../AGENTS.md). |

**Note:** Copilot only discovers slash commands from `.github/prompts/*.prompt.md`. Cursor uses `.cursor/commands/`. Keep both in sync when adding phases. Use **`/workflows.*`** (plural), not `/workflow.*`.

**Do not** attach `docs/context.md`. Agents auto-read it at intake.

### Copy-paste examples

```text
/workflows.new --ticket NOFD-XXXX --name household-enrollment --tests both
```

```text
/workflows.fix --ticket NOFD-3042 --name fix-promo-overlap --tests qa
"POST /discounts returns 500 when PAUSED discount overlaps. Expected: 409 DISCOUNT_OVERLAP."
```

```text
/workflows.enhance --ticket NOFD-XXXX --name discount-program-extend-enddate --tests qa
```

```text
/sdlc.spec --ticket NOFD-XXXX --name household-enrollment --tests both
```

### Required inputs

| Situation | Agent must |
|-----------|------------|
| No PRD path on `/workflows.new` | Ask for path (or confirm authoring a *new* PRD) — do not invent scope |
| No `--tests` (any workflow) | Ask for `qa`, `dev`, or `both` once — do not guess |
| Bug without repro | Ask for steps / expected / actual before coding |
| Enhancement without clear scope | Stop and ask for delta description |

### Done when

- All phases through `/sdlc.sync` complete
- Selected test track(s) updated per `--tests`
- `specs/<id>/spec.md` approved and `specs/<id>/context.md` marked `status: complete`
- `docs/context.md` updated with current FA state
- No silent invention of APIs or tables

---

## 2. Phase sequence

```
/sdlc.init                    [greenfield empty repo only — before first feature]
/sdlc.spec (HARD STOP: approve spec)
    → /sdlc.design            [conditional — skip if no-structural-change]
    → /sdlc.contracts         [conditional — skip if no-api-change]
    → /sdlc.test-plan         [qa and/or dev plans per --tests]
    → /sdlc.plan
    → /sdlc.tasks
    → /sdlc.implement         [if --tests=dev|both: author src/test + refresh test-plan-dev; loop ≤3]
    → /sdlc.verify
    → /sdlc.sync              [NEVER skip]
```

Conditional skips: agent assesses `spec.md` impact flags, states reasoning, confirms with you.

**Dev track:** create `test-plan-dev.md` in `/sdlc.test-plan`; **implement** owns JUnit/IT authorship and Status updates — no mandatory post-implement Track B re-run.

---

## 3. What lives where

| Path | Role | Who edits |
|------|------|-----------|
| **This file** | Human + operator guide | Maintainers |
| [`ai-sdlc/commands/`](commands/) | Phase playbooks (`/sdlc.*`) | Maintainers |
| [`ai-sdlc/workflows/`](workflows/) | Orchestrators (`/workflows.*`) | Maintainers |
| [`ai-sdlc/rules/`](rules/) | Guardrails (all always-on), including [`local-audit.md`](rules/local-audit.md) | Maintainers |
| [`ai-sdlc/templates/`](templates/) | Blank artifact shapes | Maintainers |
| `local/audit/` | Per-chat session audit files (gitignored) | Agent only — never push |
| [`docs/context.md`](../docs/context.md) | Live system state (agent-maintained) | Agent via `/sdlc.sync` |
| [`docs/proposals/`](../docs/proposals/) | Human-authored solution documents | Architects / tech leads |
| [`docs/requirements/`](../docs/requirements/) | PRD seeds | Product (AI: read-only) |
| [`docs/design/`](../docs/design/) + [`contracts/`](../docs/contracts/) | Regenerable engineering artifacts | AI + engineers |
| [`specs/`](../specs/) | Per-ticket execution layer | Agent (one folder per ticket) |
| [`src/`](../src/) | Java code | AI + engineers |
| [`.cursor/`](../.cursor/) / [`.github/`](../.github/) / [`AGENTS.md`](../AGENTS.md) | Thin adapters → point here | Keep thin |

---

## 4. Accuracy first, then tokens

Full rule: [`rules/context-economy.md`](rules/context-economy.md).

**Must load for accuracy:**
- `docs/context.md` (always first)
- `specs/<id>/spec.md` + `specs/<id>/context.md` (if a spec is in flight)
- Current command playbook (`ai-sdlc/commands/<phase>.md`)
- Seed PRD for the in-scope FA (when running `/sdlc.spec`)
- For design/contracts: existing `docs/design/` + `docs/contracts/` as needed

**Must not load:**
- FA-2…FA-8 PRDs when work is FA-1 only
- Entire `docs/` tree "just in case"
- Re-reading unchanged files every phase

If accuracy and economy conflict → **accuracy wins**.

---

## 5. Extending to a new FA / capability

Workflows and commands stay **generic**. New work = new ticket + new **capability** slug, not new commands.

**Empty repo:** run `/sdlc.init` first (interactive scaffold). This repo already exists — do not re-init; use workflows only.

1. Add seed PRD under `docs/requirements/functional-areas/`.
2. Optionally add a solution document under `docs/proposals/` (capability-named; **no** ticket/FA in the filename).
3. Run `/workflows.new --ticket NOFD-XXXX --name household-enrollment --tests both` (example — use a real ticket; `--name` is a capability slug, **not** `fa2-…`).
4. Agent creates `specs/NOFD-XXXX-household-enrollment/` and starts the sequence.

No new `/workflows.new-fa2`. Same three orchestrators forever. FA labels belong in PRD paths/bodies only — not in `--name` or durable `docs/` filenames (except `docs/requirements/`).

---

## 6. Local session audit

Policy: [`rules/local-audit.md`](rules/local-audit.md). **On by default** for every agent (Cursor, Copilot, …).

- **Files:** `local/audit/<YYYYMMDD-HHMMSS>-<session-label>.md` (one file per chat; append entries). Entire `local/` is gitignored.
- **Triggers:** every `/sdlc.*` / `/workflows.*` (or follow of those playbooks); any other turn that uses tools or edits files.
- **Disable:** say `disable audit` or `no audit` (this chat only). Agent asks for a session label once (default `untitled`).
- **Legacy:** `local/ai-sdlc-audit.md` may remain; new sessions use `local/audit/`.

## 7. Non-negotiables

- Substance lives in `ai-sdlc/` + `docs/` + `src/` + `specs/` — adapters stay thin.
- `docs/requirements/` read-only unless you ask for a *new* PRD.
- `docs/context.md` auto-read — never a user attach step.
- `--tests=qa|dev|both` mandatory on every workflow.
- Incomplete work → gap register, not speculative APIs/tables.
- `specs/<id>/spec.md` must be approved before downstream phases run.
- `/sdlc.sync` never skipped.
- Local audit files stay under `local/` — do not commit unless you explicitly ask.
