# Rule: Security

Mandatory checks for AI-assisted changes in this service.

## Always

- No secrets in source, docs, or prompts (tokens, passwords, private keys)
- Validate and sanitize external inputs at API boundaries per the error-code catalog
- Do not weaken authz/authn (Sandbox / JWT) without an explicit design change
- Prefer least privilege for new integrations (Meson, Boson, DB, messaging)

## Known patterns to avoid / flag

- Returning full stack traces in API 500 responses (`additionalInfo.stackTrace`) — mark `TODO` if present; do not expand the leak
- Hardcoded live credentials in `application*.properties` — keep empty / `${ENV}` placeholders only
- Logging PII at info level in hot paths

## Before merge

- Review for injection, over-exposure of PII, and unsafe deserialization
- Confirm OpenAPI security scheme (public and/or internal YAML) still matches the controller auth model and Swagger annotations
