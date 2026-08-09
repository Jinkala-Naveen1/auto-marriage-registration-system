# Rule: Docs sync

Every change that affects behaviour, interfaces, or verified ACs must update **dependent documentation in the same change set**.

## Must update when

| Change type | Typical docs to touch |
|-------------|------------------------|
| API / event / error code | `docs/contracts/**` + changelogs |
| Design / lifecycle / retry | `docs/design/**` |
| Implementation progress / gaps | `docs/implementation/**` (bootstrap, gap register) |
| AC→test mapping | `docs/test/qa/coverage.md` (QA track); `specs/<id>/test-plan-dev.md` (Dev track) |
| Maturity / counts | `docs/README.md` |
| Harness behavior | `ai-sdlc/**`, `AGENTS.md`, `docs/governance/` |
| Global system state | `docs/context.md` (via `/sdlc.sync` only) |

## Must not

- Ship code-only changes that leave contracts or bootstrap stale
- Edit `docs/requirements/` unless the user explicitly requests a new/updated PRD
- Claim artifacts "planned" when files already exist on disk
- Edit `docs/context.md` at any phase other than `/sdlc.sync`
- Put **ticket IDs** or **FA numbers** in filenames under `docs/` outside `docs/requirements/` (use capability kebab-case names; see `/sdlc.design` Filename rule)

## Enforcement

`/sdlc.sync` is mandatory at the end of every workflow. It runs the dependency matrix walk.
