# DEV-007 developer test traceability

Status: implemented.

| Production scope | Executable evidence |
|---|---|
| Closed types, filename policy, completeness/approval rules | `EvidencePolicyTest` |
| V6 schema, optimistic metadata writes, declarations | `JdbcEvidenceRepositoryTest`, `JdbcDeclarationRepositoryTest`, `PostgresIntegrationTestSmokeTest` |
| Citizen ownership, roles, state gates, cookie/CSRF and bearer auth | `EvidenceServiceTest`, `EvidenceApiTest`, `DeclarationServiceTest`, `DeclarationApiTest` |
| Submission completeness and replay behavior | `SubmissionReadinessServiceTest`, `SubmissionServiceTest` |
| Registrar review, correction note, declaration invalidation, approval gate | `RegistrarEvidenceServiceTest`, `RegistrarEvidenceApiTest`, `JdbcCertificateRepositoryTest`, `ApplicationLifecycleTest` |
| Forced replacement and review/approval races | `EvidenceConcurrencyTest`, `JdbcCertificateRepositoryTest` |
| Restart durability | `PersistenceRestartTest` |
| Citizen → correction → resubmission → approval → certificate → public verification | `EvidenceWorkflowApiTest` |
| OpenAPI security alternatives, CSRF, versions, enums, stable errors | `ApplicationOpenApiTest` |
| No path/URL/credential echo; validated filename plus generated reference only | `EvidenceSecurityTest` |

Acceptance requires the full Maven suite, Compose validation, diff checking, and placeholder scan to pass.
