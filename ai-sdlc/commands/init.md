# /sdlc.init

Scaffold a **greenfield** empty repository into a runnable Spring Boot service.  
**Prerequisite:** `ai-sdlc/` harness already present in the repo (this command does **not** install ai-sdlc).

## Role

Interactive project bootstrap: capture tech-stack and identity inputs, write them into `docs/context.md`, and materialize a minimal runnable layout (Maven, packages, health endpoint, Flyway folder, Helm/CI/Dockerfile skeletons, docs folders, CODEOWNERS).

## Hard stops

- **Greenfield only.** If `pom.xml` or `src/main/java` already exists with application code beyond a prior init, **stop**, show the existing Project table from `docs/context.md` (if any), and ask whether the user wants an **update** (user-driven diffs only) or to abort. Do not silently overwrite.
- Do **not** invent product APIs, domain entities, or FA features — health only.

## Intake (all interactive — I2)

Ask once per field (show current value on re-run). Required answers — ask again if blank:

| Prompt | Example | Writes to |
|--------|---------|-----------|
| Service slug (`artifactId` / app name) | `discount-management` | `pom.xml`, `application.properties`, `docs/context.md`, Helm/Docker args |
| Tracking ticket | `NOFD-2918` | `docs/context.md` Project table |
| Maven `groupId` | `go.next.orbit` | `pom.xml` |
| Java package root | `go.next.orbit.discount.management` | Java sources |
| Java version | `21` | `pom.xml` |
| Spring Boot version | `3.5.x` | `pom.xml` |
| DB | `PostgreSQL` | `application.properties` notes + Flyway folder |
| Server port | `8080` | `application.properties` |
| Context path / gateway prefix (informational) | `/discount-management` | `docs/context.md` |
| CODEOWNERS entries | `@org/team` | `CODEOWNERS` |

Bare-minimum Maven dependencies only (web + test). Org parent BOM (e.g. `zeta-spring-boot-pom`) may be offered as an optional confirm — default to Spring Boot parent if user is unsure.

## Process

1. Read `docs/context.md` if present — on re-run, display Project table and ask what to change.
2. Collect prompts above.
3. Copy/adapt files from [`ai-sdlc/templates/init/`](../templates/init/README.md), substituting placeholders.
4. Create package directories under `src/main/java/<package>/` with at least:
   - `*Application.java` (`@SpringBootApplication`)
   - `controller/HealthController.java` — `GET /status/` returning healthy + version
5. Create `src/test/java/<package>/controller/HealthControllerTest.java` (smoke).
6. Create empty package placeholders as `.gitkeep` where useful: `service/`, `daowrapper/`, `entity/`, `dto/`, `validator/`, `enums/`, `exception/`, `util/`, `constants/`.
7. Create `src/main/resources/application.properties` (+ optional `application-dev.properties`), `db/migration/.gitkeep`.
8. Scaffold `helm-chart/` (Chart.yaml, values.yaml, templates stub), `Dockerfile`, and `ci.Jenkinsfile` from templates (patterns from discount-management). **Do not** create `ci.yaml`.
9. Docs skeleton (folders + `.gitkeep` unless file required):
   - `docs/requirements/functional-areas/`, `summary-notes/`, `workflows/`
   - `docs/proposals/`, `docs/design/adr/`, `docs/contracts/apis/public/`, `docs/contracts/error-codes/`, `docs/contracts/events/`
   - `docs/test/qa/`, `docs/implementation/`, `docs/assets/diagrams/`, `docs/governance/`
10. Write **`docs/context.md`** Project table + empty FA status stub + package map (health-only) + SDLC entry points — **not** an empty file.
11. Write short root `README.md` Local setup (human-oriented) if missing.
12. Smoke: `mvn -B test spotless:check` if Spotless configured; otherwise `mvn -B test`. App must answer health when run with minimal config.

## Outputs

| Artifact | Path |
|----------|------|
| Context (init inputs) | `docs/context.md` |
| Maven / app | `pom.xml`, `src/main/**`, `src/test/**` |
| Ops | `Dockerfile`, `helm-chart/`, `ci.Jenkinsfile` (no `ci.yaml`) |
| Owners | `CODEOWNERS` |
| Docs skeleton | `docs/**` |

## Review gate

- All required prompts answered and recorded in `docs/context.md`
- Health endpoint present; tests compile
- No domain/feature invention
- Greenfield / re-run consent honored

## Referenced rules

- `ai-sdlc/rules/local-audit.md`
- `ai-sdlc/rules/context-economy.md`
- `ai-sdlc/rules/coding-standards.md` (package naming after init)

## Next command

Human adds PRD under `docs/requirements/`, then `/workflows.new`.

## Example

```
/sdlc.init
→ agent prompts for service, ticket, groupId, package, versions, port, CODEOWNERS…
→ writes runnable skeleton + docs/context.md
```
