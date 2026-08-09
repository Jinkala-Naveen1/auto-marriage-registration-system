# Rule: Changelog

Maintain changelogs wherever contracts change. Entries are written by `/sdlc.contracts` and `/sdlc.sync`.

## Locations (this repo)

- `docs/contracts/apis/public/Changelog.md` (beside `public/API_Spec.yaml`)
- `docs/contracts/apis/internal/Changelog.md` (beside `internal/API_Spec.yaml`, only when that file exists)
- `docs/contracts/error-codes/Changelog.md`
- `docs/contracts/events/Changelog.md`

One changelog per OpenAPI file — do not share a single apis changelog across public and internal.

## Conventions

- **Newest entry first**
- Record date, summary, breaking vs non-breaking, related ticket ID when known
- Use `ai-sdlc/templates/changelog-entry.md`
- Keep OpenAPI `info.version` / AsyncAPI `info.version` / error catalog version aligned with changelog rows when bumping

## Consistency

Changelog text must not claim renames or code alignments that are not reflected in the YAML/markdown specs.
