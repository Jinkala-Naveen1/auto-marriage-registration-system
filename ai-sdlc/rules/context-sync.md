# Rule: Context sync

Defines when and how the agent updates `docs/context.md` and `specs/<id>/context.md`.

## Two context files — two purposes

| File | Purpose | When updated | Who updates |
|------|---------|--------------|-------------|
| `docs/context.md` | **Live source of truth** — current system state for ALL agents | End of every workflow (via `/sdlc.sync`) | Agent only, via `/sdlc.sync` |
| `specs/<id>/context.md` | **Feature-scoped execution log** — history for this ticket | After each phase completes | Agent, after each command |

## `docs/context.md` — update rules

**When to update:** Only via `/sdlc.sync` at workflow end.

**What to update:**

| Section | Update when |
|---------|-------------|
| `Active specs` | Open: when `/sdlc.spec` creates a folder. Clear: when `/sdlc.sync` completes. |
| `FA status` | A new FA is implemented or a feature is added to an existing FA |
| `Package map` | New packages added |
| `API surface` | New or changed endpoints |
| `Behaviour pins` | A behavior decision changes (rare — requires explicit user confirmation) |
| `Test tracks` | Dev track is enabled or QA track status changes |
| `Intentional non-goals` | A non-goal is resolved or a new one is added |
| `Cross-cutting decisions` | New cross-cutting decision made during this workflow |

**Integrity rules:**
- No stale entries: if FA-1 was enhanced, update FA-1 state — do not add a second entry for it
- No contradictions: if a behavior pin changes, remove or update the old entry, never leave both
- No speculative entries: only record what is implemented, not what is planned

## `specs/<id>/context.md` — structure

Initialize at `/sdlc.spec`. Update after each phase. Mark complete at `/sdlc.sync`.

```markdown
# Feature context — <ticket>-<name>

status: <draft|in-progress|complete>
type: <greenfield|brownfield-enhancement|bug>
opened: <date>
closed: <date if complete>

## References
prd: <path>
solution-doc: <path or none>
--tests: <qa|dev|both>
--threshold: <n>

## Phase log
| Phase | Status | Notes |
|-------|--------|-------|
| spec | approved | Approved YYYY-MM-DD |
| design | complete | Skipped — no structural change |
| contracts | complete | |
| test-plan | complete | QA done; Dev planned post-implement |
| plan | complete | |
| tasks | complete | 12 tasks |
| implement | complete | 2 TODOs added to gaps.md |
| verify | complete | Build green; record test status (passed / deferred with gap) |
| sync | complete | docs/context.md updated |

## Decisions made
- <decision recorded during this feature>

## Open questions
- <unresolved items, cleared when answered>
```

## When `specs/<id>/context.md` is complete

Once `status: complete` is set by `/sdlc.sync`, this file is **immutable**. It is a historical record. Do not update it for future work. Future tickets create their own context file.
