# Rule: Context economy (accuracy first)

**Priority:** (1) Accuracy against spec + context · (2) Token use.

Wrong output is more expensive than an extra file read.

## Read order for every command

1. **Always read first:** `docs/context.md` — system state, behavior pins, package map
2. **If active spec exists:** `specs/<id>/context.md` + `specs/<id>/spec.md`
3. **Per phase:** the specific artifacts that phase requires (see each command in `ai-sdlc/commands/`)
4. **Design/contracts regen:** read existing `docs/design/` + `docs/contracts/` as the phase requires

## Do not load (unless explicitly needed)

- Entire `docs/` or `src/` tree "for context" — read `docs/context.md` instead
- FA-2…FA-8 PRDs when the active spec is FA-1 scoped
- Unrelated PRDs or summary notes outside the active ticket
- Duplicate re-reads of files unchanged since the last phase

## Progressive loading

Load each command's playbook when entering that command — not all at once upfront. Batching design + contracts is acceptable for regeneration passes.

## If unsure

Read the relevant authoritative doc (`docs/context.md`, LLD, OpenAPI, error catalog). Do **not** guess to save tokens.
