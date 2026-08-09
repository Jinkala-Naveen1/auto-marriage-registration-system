# /sdlc.contracts

Define or update externally-shareable API, event, and error-code contracts.

## Role

Produce precise, versioned contracts that external consumers and the implementation both reference. OpenAPI (public and/or internal), AsyncAPI/event spec, and error catalog must be mutually consistent — same code strings in examples, catalog, and Java `ErrorCodeMapper`. In-code Swagger annotations and the matching OpenAPI YAML must stay in sync.

## Hard stops

- `specs/<id>/spec.md` must have `status: approved`.
- `/sdlc.design` must have run (or been confirmed-skipped): `specs/<id>/design.md` must exist.

## Arguments

| Argument | Required | Description |
|----------|----------|-------------|
| `--ticket` | Required | Ticket ID |
| `--threshold` | Optional | Review gate threshold (default: 95) |

## Inputs (read in this order)

1. `docs/context.md` — API surface, error code naming rules
2. `specs/<id>/spec.md`
3. `specs/<id>/design.md`
4. Existing `docs/contracts/` — for merge, not replacement

## Conditional skip (brownfield / bug)

Check `spec.md` impact flags:
- `no-api-change: true` AND error codes unchanged → propose skip. State reasoning, confirm with user.
- If an existing error code already covers the behavior → skip creating new codes; note reuse.

## Process

1. Read inputs in order above.
2. **OpenAPI** — create or update **only the file that is needed** for this change:
   - Public APIs → `docs/contracts/apis/public/API_Spec.yaml` (+ `docs/contracts/apis/public/Changelog.md`)
   - Internal APIs → `docs/contracts/apis/internal/API_Spec.yaml` (+ `docs/contracts/apis/internal/Changelog.md`)
   - Do **not** create an empty public/internal file when that surface has no endpoints
   - Health / ops endpoints (`HealthController` / health paths) are **out of scope** for OpenAPI
   - Add or update paths, schemas, examples, security definitions
   - `operationId` values must match the controller method names in the package map
   - Example `code` values in error responses must match the error catalog
   - YAML must stay in sync with controller/DTO Swagger annotations (FA-1 pattern: `SwaggerConstants` + springdoc annotations)
3. **Event spec** (`docs/contracts/events/Event_Spec.yaml`):
   - Add or update channels, message schemas
   - Field names must match API schema paths (no legacy aliases)
4. **Error catalog** (`docs/contracts/error-codes/`):
   - Add new top-level and nested validation codes
   - Code strings must match Java `ErrorCodeMapper` (same literal string)
5. Append changelog entries newest-first to each changed OpenAPI file's own `Changelog.md` (and events/error-codes changelogs as applicable) using `ai-sdlc/templates/changelog-entry.md`. Mark breaking vs non-breaking.
6. Create `specs/<id>/contracts.md` (summary: what changed, what was reused, what was skipped and why).
7. Run review gate.
8. Save `specs/<id>/review/contracts-review.md`.

## Outputs

| Artifact | Path |
|----------|------|
| Contracts summary | `specs/<id>/contracts.md` |
| OpenAPI public (if needed) | `docs/contracts/apis/public/API_Spec.yaml` |
| OpenAPI internal (if needed) | `docs/contracts/apis/internal/API_Spec.yaml` |
| Event spec (updated) | `docs/contracts/events/Event_Spec.yaml` |
| Error codes (updated) | `docs/contracts/error-codes/` |
| Changelogs (updated) | Matching `Changelog.md` beside each changed contract file |
| Review output | `specs/<id>/review/contracts-review.md` |

## Review gate

- Every documented endpoint matches the spec scope
- Public vs internal APIs land in the correct OpenAPI file (YAML split is the distinction)
- OpenAPI examples use catalog error code strings exactly
- Security scheme in OpenAPI matches the controller auth model
- Event payloads use the same domain field names as the API
- No endpoint invented beyond spec scope
- Changelogs updated; breaking changes marked

## Referenced rules

- `ai-sdlc/rules/review-gate.md`
- `ai-sdlc/rules/docs-sync.md`
- `ai-sdlc/rules/changelog.md`

## Template

- `ai-sdlc/templates/changelog-entry.md`

## Examples

### Greenfield
```
/sdlc.contracts --ticket NOFD-XXXX
→ Adds public FA-2 endpoints to docs/contracts/apis/public/API_Spec.yaml (or internal/ if internal-only)
→ Adds FA-2 events to Event_Spec.yaml
→ Adds FA-2 error codes
→ Updates each changed contract's Changelog.md
```

### Brownfield (API change)
```
/sdlc.contracts --ticket NOFD-2918
→ spec.md flags: api-change: true (endDate optional)
→ Updates docs/contracts/apis/public/API_Spec.yaml: endDate required→optional
→ Appends public Changelog.md entry: "non-breaking: endDate now optional"
```

### Bug fix (existing code covers it)
```
/sdlc.contracts --ticket NOFD-3042
→ spec.md flags: no-api-change: true; DISCOUNT_OVERLAP code already exists
→ Agent: "No API change; DISCOUNT_OVERLAP already in error catalog. Skipping /sdlc.contracts. Confirm? [Y/N]"
→ Records skip in contracts.md
```

## Next command

`/sdlc.test-plan`
