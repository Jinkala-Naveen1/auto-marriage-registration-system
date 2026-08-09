# Rule: Coding standards

Java 21 / Spring Boot 3 conventions for Discount Management. Read `docs/context.md` for the authoritative package map, API surface, and behaviour pins.

## Baseline

- Language / runtime: **Java 21**, **Spring Boot 3** (parent BOM via Zeta spring-boot POM)
- Package root: `go.next.orbit.discount.management`
- Preferred package layout (from `docs/context.md`):

```
controller/     REST (e.g. DiscountController)
service/        interfaces + service/impl/
dao/            async DB wrapper
repository/     Spring Data JPA
entity/         JPA entities + embedded JSON types
dto/            request/response models
mapper/         entity ↔ DTO
validator/      create/update validators
enums/          status, type, ErrorCode, ErrorCodeMapper
event/          Atropos publisher
exception/      domain exceptions + GlobalExceptionHandler
sandbox/        Sandbox object providers
util/           shared helpers
constants/      shared constants (incl. `SwaggerConstants`)
```

- Match existing style: Lombok, async `CompletionStage`, Spectra/Olympus logging, Spotless google-java-format
- Error code strings in `ErrorCodeMapper` must match `docs/contracts/error-codes/` and OpenAPI examples exactly (same literal string)
- **Swagger + OpenAPI (mandatory for all REST APIs except health/ops):**
  - Annotations and YAML stay in sync
  - Public APIs → `docs/contracts/apis/public/API_Spec.yaml`; internal APIs → `docs/contracts/apis/internal/API_Spec.yaml` (create only the file needed)
  - FA-1 pattern: `constants/SwaggerConstants` + springdoc annotations on controllers and request/response DTOs (`@Schema` descriptions and examples non-empty)
  - `HealthController` / health paths are exempt
- Do not implement FA-2–FA-8 domain logic in this repo
- Speculative or out-of-scope behavior: add `// TODO: <AC-ref>` or `// MISSING: <AC-ref>` and an entry in `docs/implementation/gaps.md` — do not invent behavior

## Behaviour pins (always check `docs/context.md` for current list)

Key pins to honor in every implementation phase:
- `EXPIRED` status: derived on read from `endDate` — never persisted via a job
- Idempotency: payload hash check on create
- Overlap check: native query against ACTIVE and PAUSED discounts
- Events: published to Atropos after persist, not before

## DB migrations

- Flyway-style under `src/main/resources/db/migration/`
- Applied out-of-band via Helm — document apply steps in the root `README.md` (Local setup)
