# Rule: Traceability

Keep a clear chain: **PRD / story → acceptance criteria → test cases → code**.

## Expectations

- Every active in-scope AC is listed in `specs/<id>/spec.md` with an ID
- Each AC has a planned TC ID on the active `--tests` track(s) in `specs/<id>/test-plan-qa.md` or `test-plan-dev.md` (Status may be `deferred` when that track is out of scope)
- **Dev track:** map **production type → test**; AC/ticket is a required cross-link, not the sole driver
- Bug fixes add or update a regression TC ID linked to the defect on the selected track(s) (Dev: on the failing production type)
- Do not mark ACs "covered" without a real mapping
- Code gaps use `// TODO:` / `// MISSING:` with AC id and appear in `docs/implementation/gaps.md`

## Primary artifacts

| Artifact | Path |
|----------|------|
| QA test plans (per ticket) | `specs/<id>/test-plan-qa.md` |
| Dev test notes (per ticket) | `specs/<id>/test-plan-dev.md` |
| Cross-spec AC coverage matrix | `docs/test/qa/coverage.md` |
| Gap register | `docs/implementation/gaps.md` |
| Legacy FA-1 QA plan | `docs/test/qa/discount-program-sync-test-plan.md` |
