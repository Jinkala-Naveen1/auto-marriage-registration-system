# DEV-005 developer test plan

## Scope

PostgreSQL 17 Testcontainers tests verify durable OTP challenges, sessions, browser cookie/CSRF
behavior, mobile bearer behavior, stable errors, concurrency, restart resolution, compatibility
adapters, OpenAPI contracts, and existing application regressions.

## Production-type traceability

| Production type or boundary | Focused evidence |
|---|---|
| `AuthProperties`, `ClientType` | `AuthPropertiesTest` |
| `CredentialHasher`, `RequestSourceKey`, `ProviderReference` | `CredentialHasherTest`, `OtpChallengeServiceTest` |
| `OtpProvider`, `DevelopmentOtpProvider`, `UnavailableOtpProvider` | `OtpChallengeServiceTest`, `OtpProviderConfigurationTest` |
| `OtpChallenge`, `OtpChallengeRepository`, `JdbcOtpChallengeRepository` | `JdbcOtpChallengeRepositoryTest`, `OtpChallengePolicyIntegrationTest` |
| `OtpChallengeService`, `ChallengeResponse`, `VerifiedChallenge` | `OtpChallengeServiceTest`, `OtpChallengePolicyIntegrationTest` |
| `AuthSession`, `SessionRepository`, `JdbcSessionRepository` | `JdbcSessionRepositoryTest`, `AuthenticationPersistenceTest` |
| `AuthenticationService`, `SessionCredentials`, `AuthenticatedPrincipal` | `AuthenticationServiceTest`, `AuthenticationConcurrencyTest`, `AuthenticationPersistenceTest` |
| `AuthenticationResolver` | `AuthenticationResolverTest`, `CsrfApiTest` |
| `CsrfInterceptor`, `AuthWebConfiguration` | `CsrfApiTest`, `WebAuthenticationApiTest` |
| `AuthApiModels`, `AuthenticationException`, `AuthenticationController` canonical browser API | `WebAuthenticationApiTest`, `CsrfApiTest`, `ApplicationOpenApiTest` |
| `AuthApiModels`, `AuthenticationException`, `AuthenticationController` canonical and deprecated mobile API | `MobileAuthenticationApiTest`, `AuthApiTest`, `ApplicationOpenApiTest` |
| Authentication persistence, log secrecy, and migration schema | `AuthenticationPersistenceTest`, `AuthenticationSecurityTest`, `PostgresIntegrationTestSmokeTest` |
| Protected application authorization after authentication migration | `ApplicationDraftApiTest`, `SubmissionApiTest`, `OptimisticUpdateApiTest`, `EndToEndApiTest` |
| Canonical paths, deprecated adapters, cookie/header schemes, and stable errors | `ApplicationOpenApiTest`, `MobileAuthenticationApiTest`, `WebAuthenticationApiTest` |

## Required verification

```powershell
.\backend\mvnw.cmd -f backend\pom.xml test
docker compose config --quiet
git diff --check
```

## Verification result

On 2026-08-11, the Maven suite completed with **141 tests, 0 failures, 0 errors, and
0 skipped** against PostgreSQL 17 Testcontainers. `docker compose config --quiet` and
`git diff --check` are required to remain clean at handoff.
