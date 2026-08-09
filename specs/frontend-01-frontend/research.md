# Research — frontend-01: Frontend Citizen Foundation

> Produced during `/sdlc.design`. Product decisions remain in `spec.md`; this file records technical alternatives.

## Decisions

### D1 — Accessible component foundation

**Context:** The MVP needs accessible, responsive primitives without a bespoke design system.  
**Options considered:**
- (a) Material UI with a small semantic theme and application wrappers.
- (b) Tailwind plus an accessible primitive library.
- (c) Custom components and CSS.
**Decision:** Material UI with theme tokens and thin application-specific composition components.  
**Why:** It is the proposal's recommended MVP path and provides mature accessible primitives with less foundation work.  
**Rejected:** Tailwind requires more local composition policy; a custom system contradicts the MVP exclusion.  
**Locks:** Components consume theme tokens; no parallel bespoke design system is introduced.

### D2 — Backend-independent development boundary

**Context:** Backend development is proceeding separately and integration is intentionally deferred.  
**Options considered:**
- (a) Hard-code screen data.
- (b) Define feature service ports and implement deterministic network-level mocks.
- (c) Invent provisional backend endpoints and DTOs.
**Decision:** Typed feature service ports, TanStack Query hooks, and deterministic Mock Service Worker scenarios; later generated OpenAPI adapters implement the same ports.  
**Why:** Screens exercise real asynchronous behavior while backend contracts remain uninvented and replaceable.  
**Rejected:** Hard-coded data bypasses error/loading behavior; provisional contracts would conflict with the parallel backend stream.  
**Locks:** Mock payloads are frontend view fixtures, not claimed backend DTOs or OpenAPI contracts.

### D3 — Session representation

**Context:** Production authentication will use an HttpOnly cookie that JavaScript cannot read.  
**Options considered:**
- (a) Persist a bearer token in localStorage.
- (b) Model authentication through a session-status query and credentialed requests.
- (c) Store a token only in React memory.
**Decision:** A session-status query is authoritative; requests use `credentials: include`, and mutation success invalidates/refetches session state. CSRF is an adapter concern finalized at integration.  
**Why:** It matches the approved cookie boundary and prevents credential persistence in application code.  
**Rejected:** Browser storage is insecure for long-lived credentials; memory tokens do not implement the approved session model.  
**Locks:** No auth token field exists in frontend state, URLs, logs, fixtures, or telemetry.

### D4 — Localization delivery

**Context:** Every delivered state requires English and Telugu.  
**Options considered:**
- (a) Inline bilingual strings.
- (b) Translation namespaces with runtime language selection and English fallback.
- (c) English-only content with future placeholders.
**Decision:** Feature-scoped translation namespaces, English fallback, Telugu resources, persisted non-sensitive language preference, and tests that fail on missing keys.  
**Why:** It delivers both languages without scattering strings through components.  
**Rejected:** Inline strings are unmaintainable; English-only contradicts the clarified requirement.  
**Locks:** User-visible copy comes from translation resources, including validation and asynchronous states.

### D5 — Quality and visual baselines

**Context:** Both QA and Dev tracks are selected.  
**Options considered:**
- (a) Unit tests only.
- (b) Vitest/RTL with accessibility assertions, Playwright browser journeys, and Storybook/Playwright visual baselines.
- (c) Browser tests only.
**Decision:** Use the layered option (b), with deterministic mock scenarios shared at the fixture level.  
**Why:** It covers component logic, keyboard/accessibility behavior, responsive journeys, and intentional visual change.  
**Rejected:** Either single-layer alternative leaves material risk untested.  
**Locks:** Verification exposes separate typecheck, lint, unit/component, build, accessibility, E2E, and visual commands.

