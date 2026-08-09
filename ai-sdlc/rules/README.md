# ai-sdlc/rules/

Always-on guardrails. Every command honors all rules here.

## Rule index

| Rule | Purpose | Used by |
|------|---------|---------|
| [review-gate.md](review-gate.md) | Review scoring mechanics, retry logic, threshold | All commands |
| [context-sync.md](context-sync.md) | When/how to update `docs/context.md` and `specs/<id>/context.md` | `/sdlc.spec`, `/sdlc.sync` |
| [context-economy.md](context-economy.md) | Read `docs/context.md` first; avoid full-repo scans | All commands |
| [docs-sync.md](docs-sync.md) | Dependency matrix: what to update when something changes | `/sdlc.design`, `/sdlc.contracts`, `/sdlc.test-plan`, `/sdlc.sync` |
| [traceability.md](traceability.md) | AC→TC→code chain, gap register rules | `/sdlc.test-plan`, `/sdlc.implement`, `/sdlc.sync` |
| [coding-standards.md](coding-standards.md) | Java 21, Spring Boot 3 conventions | `/sdlc.implement` |
| [security.md](security.md) | Auth, input validation, secrets | `/sdlc.implement`, `/sdlc.verify` |
| [changelog.md](changelog.md) | Changelog format, newest-first, breaking vs non-breaking | `/sdlc.sync`, `/sdlc.contracts` |
| [local-audit.md](local-audit.md) | Local session audit under `local/audit/` (gitignored; on by default) | All agent turns (dual trigger) |
