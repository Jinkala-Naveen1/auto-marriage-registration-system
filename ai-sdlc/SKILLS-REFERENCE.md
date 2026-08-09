# AI SDLC capabilities reference

This directory contains the repository's AI-assisted SDLC playbooks. They are
implemented as commands, workflows, rules, and templates rather than individual
`SKILL.md` files.

## Start here

Read [`GETTING-STARTED.md`](GETTING-STARTED.md) first. Every command must read
[`docs/context.md`](../docs/context.md) before doing work. If a feature spec is
active, read its `context.md` and `spec.md` next.

The normal feature sequence is:

```text
/sdlc.spec
  -> /sdlc.design       (when structural design is needed)
  -> /sdlc.contracts    (when APIs, events, or errors change)
  -> /sdlc.test-plan
  -> /sdlc.plan
  -> /sdlc.tasks
  -> /sdlc.implement
  -> /sdlc.verify
  -> /sdlc.sync
```

Every phase has a review gate. `/sdlc.sync` is mandatory at the end of a
workflow.

## Commands

| Command | Purpose | Main output |
|---|---|---|
| `/sdlc.init` | Scaffold a greenfield Spring Boot service with Maven, Java, health endpoint, test, Dockerfile, Helm, Jenkins, Flyway folder, ownership, and documentation skeleton. | Runnable service scaffold |
| `/sdlc.spec` | Convert a PRD and optional solution document into an approved, traceable feature specification. | `specs/<id>/spec.md` and context |
| `/sdlc.clarify` | Identify and resolve open questions in an existing artifact. | Updated artifact and decisions |
| `/sdlc.design` | Produce high-level, low-level, database, and integration design for a capability. | `docs/design/` and spec design artifacts |
| `/sdlc.contracts` | Define or update public/internal OpenAPI, Swagger annotations, events, and error codes. | `docs/contracts/` |
| `/sdlc.test-plan` | Create QA and/or developer test plans. Requires `--tests=qa`, `dev`, or `both`. | `specs/<id>/test-plan-*.md` |
| `/sdlc.plan` | Turn the approved design into a phased implementation plan. | `specs/<id>/plan.md` |
| `/sdlc.tasks` | Break the plan into dependency-ordered, atomic implementation tasks. | `specs/<id>/tasks.md` |
| `/sdlc.implement` | Execute the task plan, write production code, and create developer tests when selected. | Source code, tests, updated task status |
| `/sdlc.verify` | Run build, tests, formatting, static checks, and implementation/spec verification. | Verification report |
| `/sdlc.converge` | Compare the current implementation with its spec, plan, and tasks; record remaining work. | Convergence findings/tasks |
| `/sdlc.review` | Re-score an artifact or phase after manual edits or before proceeding. | Review report and gate result |
| `/sdlc.sync` | Synchronize specs, context, changelogs, gaps, and dependent documentation. | Updated docs and completed context |

### Greenfield service setup

Use `/sdlc.init` only in an empty or genuinely greenfield repository. It does
not invent business APIs or domain entities. It creates a health-only service
and the operational skeleton, including `ci.Jenkinsfile`, Docker, and Helm.

The generated Jenkins template uses the repository's `MavenDockerPublish`
pattern. `ci.yaml` is environment-specific and is intentionally not generated
by init.

### Required workflow arguments

The three orchestrators require a ticket, capability name, and test track:

```text
/workflows.new --ticket NOFD-XXXX --name capability-name --tests=both
/workflows.enhance --ticket NOFD-XXXX --name capability-name --tests=qa
/workflows.fix --ticket NOFD-XXXX --name defect-name --tests=dev
```

`--tests` is mandatory; do not infer a default.

## Workflow orchestrators

| Workflow | Use when | Behavior |
|---|---|---|
| `/workflows.new` | New feature or greenfield functional area in an existing service. | Runs the full specification-to-sync pipeline. |
| `/workflows.enhance` | Extending an existing capability. | Uses a delta spec and conditionally skips design/contracts when there is no structural or API change. |
| `/workflows.fix` | Correcting a defect or regression. | Captures reproduction and expected behavior, then usually skips design/contracts unless the fix changes structure or contracts. |

All workflows enforce approval before downstream phases, review gates after
phases, selected test tracks, traceability, and final synchronization.

## Rules and guardrails

| Rule | What it controls |
|---|---|
| `context-economy.md` | Read order and progressive loading to keep context accurate and focused. |
| `context-sync.md` | Ownership and update rules for global and feature context files. |
| `coding-standards.md` | Java/package conventions, layering, migrations, and behavior pins. |
| `security.md` | Security checks and patterns to avoid before merge. |
| `traceability.md` | Links between requirements, design, contracts, tasks, code, and tests. |
| `review-gate.md` | Scoring model, default 95% threshold, and hard-stop behavior. |
| `docs-sync.md` | Documentation dependency updates and synchronization enforcement. |
| `changelog.md` | Changelog locations and entry conventions. |
| `local-audit.md` | Per-session audit records under gitignored `local/audit/`. |

## Templates

Templates provide the expected shape for generated artifacts:

- `prd.md` — product requirements
- `spec.md` — approved feature specification
- `research.md` — research notes
- `solution-design.md` — solution/HLD design
- `lld.md` — low-level design
- `plan.md` — implementation plan
- `tasks.md` — atomic task breakdown
- `test-plan-dev.md` — developer test plan
- `test-plan-qa.md` — QA/SDET test plan
- `review.md` — review-gate report
- `changelog-entry.md` — changelog entry
- `local-audit.md` — session audit structure

The `templates/init/` directory additionally contains scaffolds for:

- Maven `pom.xml`
- Spring Boot application and health controller
- Health smoke test
- `application.properties`
- Dockerfile
- `ci.Jenkinsfile`
- Helm chart
- CODEOWNERS
- Root README
- `docs/context.md`

## Repository-specific non-negotiables

- Read `docs/context.md` first on every command.
- Do not edit `docs/requirements/` unless explicitly authoring a new PRD.
- A spec must have `status: approved` before design, contracts, testing, or implementation.
- Use `// TODO:` or `// MISSING:` plus `docs/implementation/gaps.md` for incomplete work.
- Keep adapters thin; durable content belongs under `ai-sdlc/`, `docs/`, `specs/`, or `src/`.
- Finish workflows with `/sdlc.sync`.

## Related documentation

- [`GETTING-STARTED.md`](GETTING-STARTED.md) — operator guide and command sequence
- [`commands/README.md`](commands/README.md) — command dependencies and skip rules
- [`workflows/README.md`](workflows/README.md) — workflow orchestration details
- [`rules/README.md`](rules/README.md) — rule index
- [`templates/README.md`](templates/README.md) — template index
