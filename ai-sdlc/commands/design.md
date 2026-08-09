# /sdlc.design

Produce or update HLD, LLD, and database design for the scoped change.

## Role

Translate the approved spec into concrete architectural decisions: component interactions, data model changes, sequence flows, retry/failure handling, and integration points.

- **`docs/design/`** — durable, **capability-owned** docs (updated in place across tickets)
- **`specs/<id>/design.md`** — **this ticket’s** decisions, links, and deviations only

## Hard stops

- `specs/<id>/spec.md` must have `status: approved`. If not → stop, prompt user to approve the spec first.

## Arguments

| Argument | Optional | Description |
|----------|----------|-------------|
| `--ticket` | Required | Ticket ID to identify active spec |
| `--threshold` | Optional | Review gate threshold (default: inherited from workflow or 95) |

## Inputs (read in this order)

1. `docs/context.md` — system state, behavior pins, package map
2. `specs/<id>/spec.md` (verify `status: approved`)
3. Existing `docs/design/` files — **search before creating**; extend in place when the capability already has a home
4. `docs/proposals/<solution-doc>` if `solution-doc` is set in `spec.md`
5. Existing `specs/<id>/research.md` if present (update in place)

## Conditional skip (brownfield / bug)

Check `spec.md` impact flags:
- `no-structural-change: true` → propose skip. State: *"No structural change flagged. Proposing to skip /sdlc.design. Confirm? [Y/N]"*
- If user confirms skip: record skip reason in `specs/<id>/design.md` and move to next phase.
- If user says N: run design as normal.

## Capability ownership rule (extensibility)

Durable HLD/LLD docs are owned by **capability**, not by ticket ID or FA number. Future enhancements use a **different ticket** but must edit the **same** capability docs.

### Filename rule (strict)

Under `docs/` **except** `docs/requirements/`, filenames must **not** contain ticket IDs (`NOFD-…`, `ODF-…`, …) or FA numbers (`FA1`, `FA-01`, `fa2`, …).

| Allowed | Forbidden |
|---------|-----------|
| `household-enrollment-hld.md` | `fa2-package-assignment-mapping-hld.md` |
| `discount-program-synchronization-solution.md` | `FA1-discount-program-synchronization-solution.md` |
| `discount-program-sync-test-plan.md` | `FA-01-sync-test-plan.md` |

Ticket/FA labels belong in file **body**, `specs/<ticket-id>-<slug>/`, and `docs/requirements/` only.

| Situation | Action |
|-----------|--------|
| Spec extends an **existing** capability (same APIs/flows/tables already designed) | **Update those HLD/LLD files in place.** Do not create a parallel `*-hld.md` / `*-lld.md` for the new ticket. |
| Spec introduces a **new** capability (new domain next to existing ones) | Create **one** HLD + LLD pair named by capability (kebab-case), e.g. `household-enrollment-hld.md` — **not** `fa2-…`, **not** `NOFD-XXXX-…`. One capability doc set may cover multiple related APIs in the same FA. |
| Cross-cutting decision change | Add/update an ADR under `docs/design/adr/`; link from HLD/LLD. |
| Schema change | Always update the shared DB design doc (e.g. `discount-program-db-design.md`) — never a second DB design per FA/ticket. |

**Before creating any new file under `docs/design/`:**

1. List existing `docs/design/*-hld.md` / `*-lld.md` (and related ADRs).
2. Ask: *Which capability owns this change?* Match by domain (e.g. discount program sync vs package assignment mapping), not by FA label in the PRD.
3. If a match exists → **edit in place**; record the delta in `specs/<id>/design.md`.
4. If no match → create capability-named HLD/LLD once; still write ticket delta in `specs/<id>/design.md`.
5. If ownership is ambiguous → **ask the user** which existing doc to extend; do not assume and fork.

**Never** create a new HLD/LLD solely because the ticket or FA number is new.

Ticket-scoped `specs/<id>/design.md` always includes:
- What this ticket changed (delta)
- Links to the durable `docs/design/` files touched
- Deviations / non-goals

## Process

1. Read inputs in order above.
2. Assess scope: new capability vs enhancement of existing capability vs bug fix. Record **persistence mode** (`flow-forward` vs `living-spec`) in `specs/<id>/design.md`.
3. Apply **Capability ownership rule** — resolve target HLD/LLD paths before writing.
4. **Phase 0 — Research:** create/update `specs/<id>/research.md` using `ai-sdlc/templates/research.md`:
   - Alternatives considered, decision, why, what is locked
   - Do not duplicate Clarified decisions (product Q&A) or full ADRs — link ADRs when a decision graduates to durable
5. **HLD** — update or create using `ai-sdlc/templates/solution-design.md`:
   - Purpose, architecture overview, sync/async flows, failure handling
   - References to LLD, contracts, DB design
   - Mermaid diagrams preferred
6. **LLD** — update or create using `ai-sdlc/templates/lld.md`:
   - Sequences, state machines, retry model, component boundaries
   - Encode behavior pins from `docs/context.md` (idempotency, optimistic lock, EXPIRED derivation, etc.)
   - No contradictions with HLD on retry, expiry, or audit ownership
7. **Database design** — update the shared DB design doc (e.g. `docs/design/discount-program-db-design.md`):
   - New tables, columns, indexes, JSONB notes
   - Document intentional absences (e.g. no audit table)
   - New columns → new Flyway migration (named in design, authored in `/sdlc.implement`)
8. Write/update `specs/<id>/design.md` (ticket delta + links — see above).
9. Run review gate.
10. Save `specs/<id>/review/design-review.md`.

## Outputs

| Artifact | Path |
|----------|------|
| Research / alternatives log | `specs/<id>/research.md` |
| Ticket design decisions (delta) | `specs/<id>/design.md` |
| Capability HLD (updated or new once) | `docs/design/<capability>-hld.md` |
| Capability LLD (updated or new once) | `docs/design/<capability>-lld.md` |
| Database design (always updated in place) | `docs/design/discount-program-db-design.md` |
| ADR (only if a new decision warrants one) | `docs/design/adr/` |
| Review output | `specs/<id>/review/design-review.md` |

## Review gate

Score design against `specs/<id>/spec.md` ACs:
- Every in-scope AC has a design decision covering it
- HLD and LLD agree on retry, expiry, and audit model
- Behavior pins from `docs/context.md` honored — no contradictions
- No features invented beyond spec scope
- Intentional non-goals documented (not silently omitted)
- **No duplicate capability docs** — enhancement tickets must update existing HLD/LLD, not add a second copy

## Referenced rules

- `ai-sdlc/rules/review-gate.md`
- `ai-sdlc/rules/docs-sync.md`
- `ai-sdlc/rules/context-economy.md`

## Templates

- `ai-sdlc/templates/solution-design.md` (HLD)
- `ai-sdlc/templates/lld.md` (LLD)

## Examples

### New capability (first time)
```
/sdlc.design --ticket NOFD-XXXX
→ Spec introduces household enrollment (association + package hierarchy mapping; no existing capability doc)
→ Creates: docs/design/household-enrollment-hld.md
→ Creates: docs/design/household-enrollment-lld.md
→ Updates: docs/design/discount-program-db-design.md
→ Creates: specs/NOFD-XXXX-household-enrollment/design.md  (ticket delta + links)
```

### Enhancement (different ticket, same capability)
```
/sdlc.design --ticket NOFD-XXXX
→ Spec adds bulk import to household-enrollment mapping APIs
→ Finds: docs/design/household-enrollment-hld.md / -lld.md
→ Updates those files in place (new sections / sequences)
→ Updates: docs/design/discount-program-db-design.md if schema changes
→ Creates: specs/NOFD-XXXX-household-enrollment-bulk/design.md  (delta only — no new HLD/LLD files)
```

### Brownfield on existing capability (structural)
```
/sdlc.design --ticket NOFD-2918
→ spec.md flags: db-schema-change: true, lifecycle-change: true
→ Updates existing discount-program sync HLD/LLD + DB design in place
→ Ticket design.md records what changed
```

### Bug fix
```
/sdlc.design --ticket NOFD-3042
→ spec.md flags: no-structural-change: true
→ Agent: "No structural change flagged. Proposing to skip /sdlc.design. Confirm? [Y/N]"
→ User: Y → records skip in design.md, proceeds to /sdlc.contracts
```

## Next command

`/sdlc.contracts`
