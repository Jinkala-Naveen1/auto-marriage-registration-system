# QA / SDET — Acceptance Criteria Coverage

> **Agent:** This file is the cross-spec AC coverage matrix. Update via `/sdlc.sync` after every QA test plan. Do not edit manually.
>
> Per-ticket test plans live in `specs/<id>/test-plan-qa.md`. This file aggregates across all tickets.

---

## Summary

| Metric | Value |
|--------|------:|
| FA-1 active ACs (in this service scope) | 55 |
| FA-1 ACs deferred to other FAs (3/4/6/7) | 23 |
| FA-1 ACs N/A (struck through in PRD) | 1 |
| ACs with mapped test cases | 55 |
| Test cases authored | 82 |
| Coverage (active ACs) | **100%** |
| Coverage (including deferred) | 71% |
| Last updated | 2026-08-09 |

```
Active AC coverage: [████████████████████] 100%
Overall (incl. deferred FA-3/4/6/7): [██████████████░░░░░░] 71%
Deferred ACs covered by: FA-3/4/6/7 test plans (future work)
```

---

## Coverage by ticket

| Ticket | Slug | Active ACs | Deferred ACs | TCs mapped | Status | Test plan |
|--------|------|:----------:|:------------:|:----------:|--------|-----------|
| FA-1 baseline | `NOFD-2918-discount-sync` | 55 | 23 | 82 | suite outline complete | [test-plan-qa.md](../../../specs/NOFD-2918-discount-sync/test-plan-qa.md) |

_New rows added by `/sdlc.sync` after each `/sdlc.test-plan` run._

### Auto Marriage Registration — frontend coverage

| Ticket | Slug | Active ACs | Deferred ACs | TCs mapped | Status | Test plan |
|---|---|:---:|:---:|:---:|---|---|
| `frontend-01` | `frontend` | 15 | 2 | 25 | planned | [test-plan-qa.md](../../../specs/frontend-01-frontend/test-plan-qa.md) |

All 15 active frontend foundation ACs have at least one planned QA case. Backend OpenAPI/error-code compatibility is deferred to the later frontend/backend convergence ticket because this slice is explicitly frontend-only.

---

## Coverage by user story (FA-1)

| User Story | Description | Active ACs | TCs mapped | Coverage | Note |
|------------|-------------|:----------:|:----------:|:--------:|------|
| US-1 | Schema validation on create | 19 | 25 | 100% | 25 TCs cover all 19 ACs |
| US-2 | Sync behavior: create, idempotency, concurrency | 12 | 8 | 100% | AC-2.4 N/A; AC-2.9 partial (adjudication = FA-3) |
| US-3 | Lifecycle management | 13 | 18 | 100% | AC-3.12/13/16 deferred (SLA3 / adj / external audit) |
| US-5 | UPC eligibility | 8 | 7 | 100% | AC-5.1/2/8/9 deferred (FA-3 adjudication) |
| US-6 | Merchant eligibility | 3 | 3 | 100% | AC-6.1/2/3/6/7/8 deferred (FA-3 adjudication) |
| US-7 | Retailer-funded flag | 2 | 2 | 100% | AC-7.2/3/4/5/7/8 deferred (FA-3/6/7) |
| **Total** | | **57 raw / 55 active** | **82** | **100%** | |

---

## Deferred ACs (to be covered by other FA test plans)

| AC IDs | Deferred to | Reason |
|--------|------------|--------|
| AC-2.9 (full), AC-3.1 (adj), AC-3.13, AC-3.16 | FA-3/4 QA | Transaction adjudication behaviors |
| AC-5.1, 5.2, 5.8, 5.9 | FA-3/4 QA | Item eligibility at POS |
| AC-6.1, 6.2, 6.3, 6.6, 6.7, 6.8 | FA-3/4 QA | Merchant restriction at POS |
| AC-7.2, 7.3, 7.4, 7.5, 7.7, 7.8 | FA-3/4/6/7 QA | Adjudication + settlement engine |

---

## Definition of done (traceability)

An AC is **mapped** when it has:
- A unique `TC-FA01-NNN` test case ID in `specs/NOFD-2918-discount-sync/test-plan-qa.md`
- Test type noted (contract / integration / E2E / manual)
- Contract ref (if API-related) pointing to OpenAPI `operationId` + error code

An AC is **deferred** when it is explicitly beyond the service boundary of `discount-management` (adjudication, settlement, SLA3 latency).
## Local document OCR

- Synthetic bride, groom, three-witness, and wedding-card PNG fixtures are readable and parsed against exact English values.
- PNG/JPEG decoding, PDF rendering/page limits, Tesseract timeout/failure handling, parser confidence states, ownership, persistence, stale confirmation, and duplicate-confirmation idempotency have automated coverage.
- The Compose backend image builds with Tesseract 5.5 and the English language pack; the bride fixture was also extracted directly inside the built image.
- OCR candidates never mutate a draft until an owning citizen submits reviewed fields with `If-Match` optimistic locking.
