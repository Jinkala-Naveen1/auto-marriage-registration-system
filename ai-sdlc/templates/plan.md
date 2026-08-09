# Plan — <ticket>: <title>

> Source: `spec.md` + `design.md` (+ `research.md` if present)  
> Status: draft | complete

---

## Pins check (gate)

*Must pass before Phase 1 of this plan is treated as ready. Re-check after design changes.*

| Pin (from `docs/context.md`) | Applies? | Honored how |
|------------------------------|----------|-------------|
| Sync-before-publish | Y/N/n/a | … |
| EXPIRED runtime-derived | Y/N/n/a | … |
| Event-stream audit (no local audit table) | Y/N/n/a | … |
| Optimistic `version` on update | Y/N/n/a | … |
| Timezone `America/Los_Angeles` | Y/N/n/a | … |
| Other pins relevant to this ticket | … | … |

**Result:** PASS | FAIL — if FAIL, stop and `/sdlc.clarify` or raise an ADR.

---

## Summary

<1–3 sentences: what this plan delivers and in what waves/MVP cut>

---

## Phase breakdown

### Phase 1: <name>
- Produces: …
- Depends on: …
- Risks / open questions: …

### Phase 2: …
…
