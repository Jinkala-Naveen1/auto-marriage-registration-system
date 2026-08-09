# ai-sdlc/commands/

Individual phase commands for the AI SDLC. Each command is independently invokable via `/sdlc.<name>`.

## Phase commands (sequential — each builds on the previous)

| Command | Invocation | Phase | Writes to |
|---------|------------|-------|-----------|
| [init.md](init.md) | `/sdlc.init` | Greenfield scaffold | `pom.xml`, `src/`, `docs/context.md`, Helm/CI/Docker, … |
| [spec.md](spec.md) | `/sdlc.spec` | AI-spec synthesis | `specs/<id>/spec.md` |
| [design.md](design.md) | `/sdlc.design` | Solution design | `specs/<id>/design.md` + `docs/design/` |
| [contracts.md](contracts.md) | `/sdlc.contracts` | API contracts | `specs/<id>/contracts.md` + `docs/contracts/` |
| [test-plan.md](test-plan.md) | `/sdlc.test-plan` | Test design | `specs/<id>/test-plan-qa.md` and/or `test-plan-dev.md` |
| [plan.md](plan.md) | `/sdlc.plan` | Implementation plan | `specs/<id>/plan.md` |
| [tasks.md](tasks.md) | `/sdlc.tasks` | Task breakdown | `specs/<id>/tasks.md` |
| [implement.md](implement.md) | `/sdlc.implement` | Code (+ Dev tests when enabled) | `src/` + `test-plan-dev.md` Status |
| [verify.md](verify.md) | `/sdlc.verify` | Build verification | `specs/<id>/review/verify-review.md` |
| [sync.md](sync.md) | `/sdlc.sync` | Docs + context sync | `docs/context.md`, `docs/implementation/gaps.md`, `README.md` (if setup changed) |

## Utility commands (invoke at any phase)

| Command | Invocation | Use |
|---------|------------|-----|
| [clarify.md](clarify.md) | `/sdlc.clarify` | Resolve open questions in any artifact |
| [review.md](review.md) | `/sdlc.review` | Re-score any stage output on demand |
| [converge.md](converge.md) | `/sdlc.converge` | Check code vs spec alignment |

## Pre-conditions for every command

1. Read `docs/context.md` first — system state, behavior pins, active FA scope.
2. If a `specs/<id>/` folder exists for active work, read `specs/<id>/context.md`.
3. Honor all `ai-sdlc/rules/`. Key rules referenced per command.
4. Every command runs a **review gate** after producing output — see `ai-sdlc/rules/review-gate.md`.

## Phase dependency order

```
init (greenfield empty repo) → spec (approved) → design → contracts → test-plan → plan → tasks → implement → verify → sync
                     ↑ conditional skip for brownfield/bug — agent assesses spec, confirms with user
```

`/sdlc.implement` owns Dev-track tests when `--tests=dev|both` (no mandatory post-implement Track B).

Utility commands (`clarify`, `review`, `converge`) may run at any point in the sequence.

## Conditional skip rules (brownfield / bug)

The agent reads the `impact-flags` section of `spec.md` to determine which phases to skip. Before skipping any phase, the agent states its reasoning and asks the user to confirm.

| impact-flag | Phase that may be skipped |
|-------------|--------------------------|
| `no-structural-change: true` | `/sdlc.design` |
| `no-api-change: true` | `/sdlc.contracts` |
| Both above | Both `/sdlc.design` and `/sdlc.contracts` |
