# /sdlc.sync

Sync docs, changelogs, and global context. **Mandatory final command for every workflow.**

## Role

Keep all dependent documentation and the global context file consistent with what was built. Walk the dependency matrix for every artifact touched in this workflow and update accordingly.

## Hard stops

- `/sdlc.verify` must have completed (build green or failures documented).

## Arguments

| Argument | Required | Description |
|----------|----------|-------------|
| `--ticket` | Required | Ticket ID |

## Inputs

1. `specs/<id>/` — all artifacts created during this workflow
2. `specs/<id>/review/verify-review.md` — build status
3. `docs/context.md` — current global state (will be updated)
4. `docs/implementation/gaps.md` — current gap register

## Dependency matrix

Walk this matrix for every artifact touched during the workflow:

| Changed artifact | Also update |
|-----------------|-------------|
| OpenAPI / events / error codes | Matching `Changelog.md` beside each changed file (`apis/public/`, `apis/internal/` when present, events, error-codes); ensure examples match catalog codes; Swagger annotations remain in sync with YAML |
| HLD / LLD / DB design | Cross-links in design docs; `docs/README.md` maturity if status changed |
| Code (new endpoints / behavior) | root `README.md` if local setup changed; `docs/implementation/gaps.md` |
| AC → test mapping | `docs/test/qa/coverage.md` (if QA track ran) |
| New ADR or harness behavior | `docs/governance/README.md` as needed; `AGENTS.md` if agent instructions changed |

## Process

1. Walk the matrix above for every file touched.
2. Append changelog entries newest-first using `ai-sdlc/templates/changelog-entry.md`; mark breaking vs non-breaking.
3. Fix broken relative links in touched docs.
4. **Update `docs/implementation/gaps.md`:**
   - Close gaps resolved by this workflow
   - Add any new `// TODO:` / `// MISSING:` found during implementation
5. **Update `docs/context.md`** — see `ai-sdlc/rules/context-sync.md`:
   - Update the relevant FA status (if a new FA shipped or a feature was added)
   - Update active specs list (clear this ticket)
   - Add any new cross-cutting decisions
   - Ensure no stale or contradictory statements remain
6. **Mark `specs/<id>/context.md` as complete:** set `status: complete`.
7. Do **not** edit `docs/requirements/` unless explicitly requested.

## Outputs

| Artifact | Path |
|----------|------|
| Global context (updated) | `docs/context.md` |
| Gap register (updated) | `docs/implementation/gaps.md` |
| Feature context (finalized) | `specs/<id>/context.md` (status: complete) |
| README local setup (updated if changed) | `README.md` |
| Changelogs (updated) | `docs/contracts/apis/public/Changelog.md`, `docs/contracts/apis/internal/Changelog.md` (if present), events/error-codes changelogs |
| Coverage matrix (updated) | `docs/test/qa/coverage.md` |

## Exit criteria

- Dependency matrix satisfied for this change set
- `docs/context.md` reflects current reality — no stale entries, no contradictions
- Gap register current
- All changelogs updated where contracts changed

## Referenced rules

- `ai-sdlc/rules/docs-sync.md`
- `ai-sdlc/rules/changelog.md`
- `ai-sdlc/rules/context-sync.md`
- `ai-sdlc/rules/traceability.md`

## Template

- `ai-sdlc/templates/changelog-entry.md`
