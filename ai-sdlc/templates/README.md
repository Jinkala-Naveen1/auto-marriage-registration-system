# ai-sdlc/templates/

Artefact scaffolds. Each template is referenced by a specific command.

## Template index

| Template | Used by command | Output path |
|----------|----------------|-------------|
| [spec.md](spec.md) | `/sdlc.spec` (greenfield/brownfield) | `specs/<id>/spec.md` |
| [review.md](review.md) | Review gate in all commands | `specs/<id>/review/<stage>-review.md` |
| [bug-report.md](bug-report.md) | `/sdlc.spec` (bug flow) | `specs/<id>/spec.md` |
| [research.md](research.md) | `/sdlc.design` Phase 0 (or `/sdlc.plan` if design skipped) | `specs/<id>/research.md` |
| [solution-design.md](solution-design.md) | `/sdlc.design` | `docs/design/<capability>-hld.md` |
| [lld.md](lld.md) | `/sdlc.design` | `docs/design/<capability>-lld.md` |
| [plan.md](plan.md) | `/sdlc.plan` | `specs/<id>/plan.md` |
| [tasks.md](tasks.md) | `/sdlc.tasks` | `specs/<id>/tasks.md` |
| [test-plan-qa.md](test-plan-qa.md) | `/sdlc.test-plan` §A | `specs/<id>/test-plan-qa.md` |
| [test-plan-dev.md](test-plan-dev.md) | `/sdlc.test-plan` §B | `specs/<id>/test-plan-dev.md` |
| [changelog-entry.md](changelog-entry.md) | `/sdlc.sync`, `/sdlc.contracts` | `docs/contracts/*/Changelog.md` |
| [prd.md](prd.md) | `/sdlc.spec` when authoring a new PRD | `docs/requirements/functional-areas/` |
| [local-audit.md](local-audit.md) | Local session audit bootstrap ([`rules/local-audit.md`](../rules/local-audit.md)) | `local/audit/<YYYYMMDD-HHMMSS>-<session-label>.md` (gitignored) |
| [init/](init/) | Greenfield service scaffold (`/sdlc.init`) | repo root + `docs/context.md` |
