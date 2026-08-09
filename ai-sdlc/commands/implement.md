# /sdlc.implement

Generate or modify Java / Spring Boot code to fulfill the task list.

## Role

Execute tasks from `specs/<id>/tasks.md` one by one. Produce production-ready Java code aligned with the design, contracts, and behavior pins. Mark each task `done` as it completes. All gaps not in scope get `// TODO:` / `// MISSING:` markers — no speculative implementation.

When `--tests=dev|both`: **this phase owns Dev-track tests** — author/update `src/test/`, keep `specs/<id>/test-plan-dev.md` Status current, and add map rows for newly discovered production types. There is **no** mandatory post-implement `/sdlc.test-plan --tests=dev` for the user.

## Hard stops

- `specs/<id>/tasks.md` must exist.
- `specs/<id>/spec.md` must have `status: approved`.

## Arguments

| Argument | Required | Description |
|----------|----------|-------------|
| `--ticket` | Required | Ticket ID |
| `--task` | Optional | Run a single task (e.g. `--task T-003`). Omit to run all pending tasks. |

## Inputs (read in this order)

1. `docs/context.md` — package map, behavior pins, error code naming rules
2. `specs/<id>/tasks.md`
3. `specs/<id>/design.md`
4. OpenAPI YAML for the API surface being changed — `docs/contracts/apis/public/API_Spec.yaml` and/or `docs/contracts/apis/internal/API_Spec.yaml` (only files that exist / are needed) — operationId strings
5. `docs/contracts/error-codes/` — error code strings
6. `specs/<id>/test-plan-dev.md` when `--tests=dev|both` (must already exist from `/sdlc.test-plan`)
7. Existing `src/` files for the packages being modified

## Process

For each `pending` task in `tasks.md`:
1. Read the task definition (what, file, acceptance).
2. Implement strictly within the task scope.
3. Follow `ai-sdlc/rules/coding-standards.md` and `ai-sdlc/rules/security.md`.
4. Use same operationId strings as OpenAPI; same error code strings as `ErrorCodeMapper`.
5. For every **new or changed** REST API (public or internal; **except** `HealthController` / health paths):
   - Keep Swagger annotations and the matching OpenAPI YAML **in sync**
   - Follow the FA-1 pattern: `SwaggerConstants` + springdoc annotations on controllers (`@Tag`, `@Operation`, `@ApiResponses`, …) and request/response DTOs (`@Schema` with non-empty descriptions and examples)
   - Error examples in annotations/YAML must match the error catalog; security scheme must match controller auth
6. Persist schema changes via Flyway migration under `src/main/resources/db/migration/`.
7. **Gap policy:** When the task is a gap marker: add `// TODO: <AC-ref> <description>` or `// MISSING: <AC-ref> <description>` — do not invent behavior.
8. Mark task `Status: done` in `tasks.md`.

### Dev tests (when `--tests=dev|both`)

After production tasks for this run are done (or continuously as types appear):

1. Re-inventory production types actually written; update `specs/<id>/test-plan-dev.md` type→test map (flip `planned` → `done` / `deferred` + gap ID; **add rows** for types discovered during implementation that were missing from the plan).
2. Author or update JUnit/IT under `src/test/` mirroring package layout so the map matches reality.
3. Do **not** leave stale `planned` rows when the production type and a matching test class already exist.
4. When `--tests=qa` only: do **not** require Dev-track test authorship (QA plan is separate).

### Quality loop (V2) — max **3** attempts

Before exiting implement when `--tests=dev|both` (or whenever `src/test/` was touched):

1. Run `mvn -B test spotless:check` (T2).
2. Walk the `/sdlc.verify` checklist (T3) informally: compile, format, tests, no new breaks from this change, note gaps for sync.
3. If either fails: fix code and/or tests, refresh `test-plan-dev.md` if needed, retry (attempt ≤ 3).
4. If still failing after 3 attempts: stop, report failures and files touched, leave tasks/tests in the best partial state — do **not** loop further.
5. Formal `/sdlc.verify` still runs as the **next workflow step** (records `verify-review.md`).

When `--tests=qa` only: still ensure production code compiles (`mvn -B -DskipTests compile` or full `test` if suite already exists); do not invent a Dev test plan.

## Outputs

| Artifact | Path |
|----------|------|
| Production code | `src/main/java/…` |
| DB migrations | `src/main/resources/db/migration/` |
| Dev tests (if `--tests=dev\|both`) | `src/test/java/…` |
| Dev test plan Status (if `--tests=dev\|both`) | `specs/<id>/test-plan-dev.md` |
| Updated task list | `specs/<id>/tasks.md` (statuses updated) |

## Checklist (per task)

- [ ] Controller paths match OpenAPI `operationId`
- [ ] Public vs internal endpoints documented in the correct OpenAPI YAML file
- [ ] Swagger annotations present (controller + request/response DTOs); descriptions/examples non-empty; in sync with YAML
- [ ] Error examples and OpenAPI security scheme match catalog / controller auth
- [ ] Validators emit catalog error code strings exactly
- [ ] Events match AsyncAPI field names where published
- [ ] Behaviour pins from `docs/context.md` respected (EXPIRED derivation, idempotency, overlap check)
- [ ] Every intentional omission documented (`// TODO:` / `// MISSING:` + gap register)
- [ ] If Dev track: `test-plan-dev.md` Status matches `src/test/` reality

## Referenced rules

- `ai-sdlc/rules/coding-standards.md`
- `ai-sdlc/rules/security.md`
- `ai-sdlc/rules/traceability.md`
- `ai-sdlc/rules/context-economy.md`

## Next command

`/sdlc.verify` then `/sdlc.sync`
