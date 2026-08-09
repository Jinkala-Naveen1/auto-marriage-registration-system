# /sdlc.verify

Prove the change compiles and passes agreed automated checks.

## Role

Validate that the implementation is buildable and testable. This is the quality gate before documentation sync. Fix build breaks caused by this change only — do not broaden refactor scope.

## Hard stops

- `/sdlc.implement` must have run (all tasks in `specs/<id>/tasks.md` marked `done` or explicitly deferred).

## Arguments

| Argument | Required | Description |
|----------|----------|-------------|
| `--ticket` | Required | Ticket ID |

## Inputs

1. `pom.xml` / `ci.Jenkinsfile` — project Maven / CI config
2. `src/` — code for this change
3. `specs/<id>/tasks.md` — to confirm all tasks complete or deferred

## Process

1. Run format/check gates enforced by the repo (e.g. Spotless `validate`).
2. Compile with the standard Maven command.
3. Run tests if present in `src/test/`. If `src/test/` is empty or dev track is deferred, record `"tests deferred"` — do not fail verify solely for missing tests when the dev track is deferred per `docs/context.md`.
4. Fix any build breaks introduced by this change (not pre-existing unrelated breaks).
5. Note any new quality gaps (coverage exclusions, known failures) — these will be added to `docs/implementation/gaps.md` in `/sdlc.sync`.
6. Create `specs/<id>/review/verify-review.md` with: compile status, test status, any breaks fixed, quality gaps noted.

## Outputs

| Artifact | Path |
|----------|------|
| Verify review | `specs/<id>/review/verify-review.md` |

## Exit criteria

- Build compiles for the scoped change
- Format/lint checks clean
- Test status recorded (passed / deferred / failed-with-follow-up)
- No new build breaks introduced by this change

## Referenced rules

- `ai-sdlc/rules/review-gate.md`
- `ai-sdlc/rules/coding-standards.md`
- `ai-sdlc/rules/security.md`

## Next command

`/sdlc.sync`
