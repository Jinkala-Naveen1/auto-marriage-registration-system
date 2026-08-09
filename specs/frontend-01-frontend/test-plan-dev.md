# Developer Test Plan — frontend-01 Frontend Citizen Foundation

**Track:** `--tests=dev` (selected as part of `both`)  
**Home:** `specs/frontend-01-frontend/test-plan-dev.md` + `frontend/src/**/*.test.ts(x)` / `frontend/e2e/`  
**Primary axis:** planned production type → real test authored during `/sdlc.implement`  
**Status:** planned; production code does not exist yet.

## Scope / functional area

White-box verification of the planned frontend bootstrap, routes, forms, session boundary, dashboard mappings/states, localization, safe error normalization, mock adapters, and shared accessibility behavior.

## Production types under test

| Production type (`frontend/src`) | Responsibility slice | Notes |
|---|---|---|
| `app/App.tsx` | Application root and route outlet | Real provider tree is tested, not a stub. |
| `app/providers/AppProviders.tsx` | Query/theme/i18n provider composition | Inject test query client/config safely. |
| `app/router/router.tsx` | Public/auth/citizen/fallback routes | Includes coming-soon route. |
| `features/authentication/ProtectedCitizenRoute.tsx` | Session/role gate and focus-safe redirects | Session is opaque. |
| `features/authentication/loginSchema.ts` | Mobile normalization/validation | Returns translation keys, not rendered strings. |
| `features/authentication/LoginPage.tsx` | Login form, pending and error behavior | No duplicate mutation. |
| `features/authentication/otpSchema.ts` | OTP validation | OTP never leaks in failures. |
| `features/authentication/VerifyOtpPage.tsx` | Challenge handling and verification flow | Replace navigation on success. |
| `features/authentication/authQueries.ts` | Session query and login/OTP/logout mutations | Retry/invalidation rules. |
| `features/dashboard/dashboardMapper.ts` | Service display model to citizen presentation | Field minimization/status/next action. |
| `features/dashboard/DashboardPage.tsx` | Loading/empty/populated/error state precedence | Action-required priority. |
| `features/public/ComingSoonPage.tsx` | Honest deferred-wizard boundary | English/Telugu. |
| `api/services.ts` | Authentication/dashboard service ports | Generated-adapter-compatible boundary. |
| `api/normalizeServiceError.ts` | Safe normalized error categories | Sanitizes correlation reference. |
| `mocks/handlers.ts` | Deterministic dev/test scenarios | Not a backend contract. |
| `i18n/index.ts` and locale resources | Initialization, switching, fallback, key parity | Complete `en`/`te`. |
| `components/feedback/AppErrorBoundary.tsx` | Route/render recovery | No raw sensitive error output. |
| `components/navigation/LanguageSwitcher.tsx` | Accessible language selection | Locale is the only persisted preference. |

## Test map (type → tests)

| Production type | Test class / method (`frontend/src` or `frontend/e2e`) | Type | AC / ticket | Error code / operationId | Status |
|---|---|---|---|---|---|
| `app/App.tsx` | `App.test.tsx#rendersProviderBackedRouteTree` | integration | FE-FND-01,03 | n/a | planned |
| `app/providers/AppProviders.tsx` | `AppProviders.test.tsx#providesThemeQueryAndI18n` | integration | FE-FND-02,03,11 | n/a | planned |
| `app/router/router.tsx` | `router.test.tsx#resolvesAllDeliveredRoutesAndFallback` | integration | FE-FND-04,05,09 | n/a | planned |
| `ProtectedCitizenRoute.tsx` | `ProtectedCitizenRoute.test.tsx#handlesLoadingAnonymousCitizenAndForbiddenRole` | component | FE-FND-05,07,13 | `unauthenticated`, `forbidden` | planned |
| `loginSchema.ts` | `loginSchema.test.ts#normalizesValidMobileAndReturnsLocalizedValidationKeys` | unit | FE-FND-06,11 | `validation` | planned |
| `LoginPage.tsx` | `LoginPage.test.tsx#submitsOnceAndRecoversFromEveryNormalizedFailure` | component | FE-FND-04,06,13 | normalized categories | planned |
| `otpSchema.ts` | `otpSchema.test.ts#validatesWithoutExposingOtp` | unit | FE-FND-06,13 | `validation` | planned |
| `VerifyOtpPage.tsx` | `VerifyOtpPage.test.tsx#handlesPastePendingFailureSuccessAndMissingChallenge` | component | FE-FND-04,06,13 | normalized categories | planned |
| `authQueries.ts` | `authQueries.test.ts#usesNoMutationRetryAndInvalidatesSessionOnSuccess` | unit | FE-FND-05,06,13 | n/a | planned |
| `dashboardMapper.ts` | `dashboardMapper.test.ts#mapsOnlyAllowedFieldsAndPrioritizesAction` | unit | FE-FND-08,13 | n/a | planned |
| `DashboardPage.tsx` | `DashboardPage.test.tsx#rendersLoadingEmptyPopulatedActionAndErrorStates` | component | FE-FND-07,08 | `network`, `server`, `unknown` | planned |
| `ComingSoonPage.tsx` | `ComingSoonPage.test.tsx#explainsDeferredFlowInBothLanguages` | component | FE-FND-09,11 | n/a | planned |
| `api/services.ts` | `services.contract.test.ts#allMockAdaptersSatisfyFrontendPorts` | contract | FE-FND-12 | frontend port methods | planned |
| `normalizeServiceError.ts` | `normalizeServiceError.test.ts#mapsCategoriesAndSanitizesCorrelationId` | unit/security | FE-FND-06,13 | normalized categories | planned |
| `mocks/handlers.ts` | `handlers.test.ts#servesEveryDeclaredDeterministicScenario` | integration | FE-FND-04–08,14 | mock scenarios | planned |
| `i18n/index.ts` and resources | `i18n.test.ts#englishAndTeluguHaveIdenticalCompleteKeySets` | unit | FE-FND-11 | n/a | planned |
| `AppErrorBoundary.tsx` | `AppErrorBoundary.test.tsx#showsLocalizedSafeRecoveryAndMovesFocus` | component/a11y | FE-FND-07,10,13 | `unknown` | planned |
| `LanguageSwitcher.tsx` | `LanguageSwitcher.test.tsx#switchesAccessiblyAndPersistsOnlyLocale` | component/a11y | FE-FND-10,11,13 | n/a | planned |
| Delivered pages/components | `accessibility.test.tsx#hasNoAutomatedAxeViolationsAcrossStatesAndLocales` | accessibility | FE-FND-06,07,09–11 | n/a | planned |
| Full application | `citizen-foundation.spec.ts#completesMockedCitizenJourneyAtTargetWidths` | e2e | FE-FND-04–11 | frontend ports | planned |
| Full application | `sensitive-data.spec.ts#doesNotLeakMobileOtpOrCredentialData` | e2e/security | FE-FND-13 | n/a | planned |
| Storybook critical states | `visual-regression.spec.ts#matchesApprovedEnglishTeluguBaselines` | visual | FE-FND-02,07,09–11,14 | n/a | planned |
| Build scripts/config | CI commands for typecheck/lint/test/build/a11y/e2e/visual | verification | FE-FND-01,14,15 | n/a | planned |

## `frontend/src` test layout

```text
frontend/
  src/
    app/**/*.test.tsx
    features/authentication/**/*.test.ts(x)
    features/dashboard/**/*.test.ts(x)
    features/public/**/*.test.tsx
    api/**/*.test.ts
    components/**/*.test.tsx
    i18n/**/*.test.ts
    mocks/**/*.test.ts
    test/accessibility.test.tsx
  e2e/
    citizen-foundation.spec.ts
    sensitive-data.spec.ts
    visual-regression.spec.ts
```

## Environments

- Vitest + React Testing Library + user-event + axe integration in local/CI jsdom.
- MSW deterministic handlers for component/integration tests and browser development.
- Playwright with Chromium/Firefox/WebKit critical smoke and target viewport projects.
- Storybook static build or Playwright page fixtures for reviewed visual states.

## Entry / exit criteria

- Every listed production type exists before its test is marked done.
- Each real production type introduced during implementation is added to this map.
- Tests invoke actual exported production behavior and do not reproduce it in test-only stubs.
- All statuses become `done` or include a specific deferred gap/owner.
- All verification commands exit successfully before `/sdlc.verify` can pass.

## Risks / deferred items

- Generated OpenAPI adapter, backend operation IDs/codes, real cookie/CSRF behavior, and integration tests are deferred to convergence.
- Actual filenames may be refined during task planning; the type responsibilities and mapping obligations remain locked.

