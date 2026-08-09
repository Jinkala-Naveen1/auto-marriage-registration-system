# Design: frontend-01 — Frontend Citizen Foundation

status: complete
ticket: frontend-01
persistence-mode: flow-forward

## Ticket delta

This ticket creates the frontend citizen capability baseline. It defines a feature-oriented React application, Material UI foundation, route/provider boundaries, mock-backed service ports, opaque HttpOnly-cookie session semantics, English/Telugu localization, accessible state handling, and layered test architecture.

## Durable design artefacts

| Artefact | Path | Change |
|---|---|---|
| HLD | `docs/design/frontend-citizen-foundation-hld.md` | Created capability-owned architecture and processing/failure model. |
| LLD | `docs/design/frontend-citizen-foundation-lld.md` | Created component, state, routing, accessibility, localization, security, mock, and test boundaries. |
| Database design | None | Intentional: no browser-owned durable domain store. |
| ADR | None | The decisions are new-capability local; promote to an ADR only if they become cross-capability policy. |

## Acceptance-criterion design map

| AC | Design coverage |
|---|---|
| FE-FND-01 | HLD solution summary; LLD component ownership. |
| FE-FND-02 | Research D1; HLD/LLD Material UI theme boundary. |
| FE-FND-03 | HLD architecture; LLD `app`, provider, form, query, and i18n ownership. |
| FE-FND-04 | HLD processing flow and sequence; LLD login/OTP behavior. |
| FE-FND-05 | LLD protected-session state model and route replacement. |
| FE-FND-06 | HLD failure handling; LLD form validation, focus, pending, and retry behavior. |
| FE-FND-07 | HLD dashboard flow; LLD state precedence and deterministic mock scenarios. |
| FE-FND-08 | LLD dashboard display model and minimal-field rule. |
| FE-FND-09 | HLD scope/flow and LLD public coming-soon ownership. |
| FE-FND-10 | LLD breakpoints, semantic/focus/error behavior, and accessible state design. |
| FE-FND-11 | Research D4; LLD language behavior, resources, fallback, and missing-key verification. |
| FE-FND-12 | Research D2; HLD service port/adaptor boundary; LLD API ownership. |
| FE-FND-13 | Research D3; HLD cookie/session failure model; LLD security and telemetry constraints. |
| FE-FND-14 | Research D5; HLD layered verification; LLD mock scenarios and Playwright visual coverage. |
| FE-FND-15 | Research D5 and HLD/LLD verification command responsibilities. |

## Deviations

- No backend OpenAPI contract is authored because backend development is explicitly outside this ticket and occurring separately.
- Typed mock fixtures model frontend scenarios and display data only; they are not a provisional backend contract.
- No database design exists because the browser must not persist domain or sensitive authentication data.

## Non-goals

- Backend implementation or frontend/backend integration.
- Application wizard and all later citizen flows.
- Registrar/admin portals, document/OCR processing, or certificate behavior.
- Bespoke design system, offline-first behavior, or sensitive browser persistence.

## Open questions

None.
