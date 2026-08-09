# docs/proposals/

Human-authored technical proposals (solution documents). These are **pre-SDLC inputs** — written by architects or tech leads before running any SDLC command.

## What belongs here

- Sequence diagrams showing system interactions
- High-level technical approach for a PRD
- Architectural constraints and decisions made before implementation
- Integration patterns with external systems

## What does NOT belong here

- Agent-generated design artifacts → `docs/design/`
- PRDs and business requirements → `docs/requirements/`
- Per-feature spec artifacts → `specs/<ticket-id>-<slug>/`

## Naming

```
<capability>-solution.md     # e.g. discount-program-synchronization-solution.md
```

**Do not** put ticket IDs (`NOFD-…`) or FA numbers (`FA1-…`, `fa2-…`) in filenames under `docs/proposals/`. Ticket/FA identity belongs in the file body and in `specs/<ticket-id>-<slug>/`.

## How proposals flow into the SDLC

1. Author/place the proposal file here before running `/sdlc.spec`.
2. Reference it at intake: `/sdlc.spec --ticket NOFD-3001 --name household-enrollment`
   Agent will ask: *"Any solution document? (optional)"* — provide the path.
3. Agent records the reference in `specs/<id>/spec.md`:
   ```yaml
   solution-doc: docs/proposals/NOFD-3001-fa2-enrollment-solution.md
   ```
4. `/sdlc.design` reads both the spec and the referenced proposal when producing design.
