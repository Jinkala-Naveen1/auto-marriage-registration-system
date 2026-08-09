# Developer Test Plan — frontend-01 Frontend Citizen Foundation

**Track:** `--tests=dev` (selected as part of `both`)  
**Home:** `specs/frontend-01-frontend/test-plan-dev.md` + `frontend/src/**/*.test.ts(x)` + `frontend/e2e/`  
**Status:** implemented and verified on 2026-08-09.

## Scope

White-box and browser verification of the frontend bootstrap, routing, forms, opaque mock session, dashboard mapping/states, localization, safe error normalization, accessibility, privacy, responsive behavior, and reviewed visual baselines.

## Production type → test map

| Production type | Real test/evidence | Type | AC ref | Status |
|---|---|---|---|---|
| `app/App.tsx` | `app/App.test.tsx` citizen journey, logout, Telugu, protected navigation | integration | FE-FND-01,03–06,09,11,13 | done |
| `app/providers/AppProviders.tsx`, `app/theme.ts` | `app/App.test.tsx`; typecheck/build; visual baselines | integration/visual | FE-FND-02,03,10 | done |
| `components/layout/AppLayout.tsx`, `navigation/FocusOnNavigation.tsx` | `test/accessibility.test.tsx` skip-link and route-focus cases | component/a11y | FE-FND-03,10 | done |
| `components/navigation/LanguageSwitcher.tsx` | `app/App.test.tsx` Telugu switch; Playwright visible/non-overlap assertions | component/e2e | FE-FND-10,11 | done |
| `components/feedback/AppErrorBoundary.tsx` | `components/feedback/AppErrorBoundary.test.tsx` safe fallback/no raw error | component/security | FE-FND-07,10,13 | done |
| `features/public/LandingPage.tsx` | App tests; Playwright desktop/mobile English/Telugu baselines | component/e2e/visual | FE-FND-04,10,11 | done |
| `features/public/ComingSoonPage.tsx` | App journey and Playwright journey final assertion | integration/e2e | FE-FND-09–11 | done |
| `features/authentication/loginSchema.ts` | `loginSchema.test.ts` normalization/validation keys | unit | FE-FND-06,11 | done |
| `features/authentication/otpSchema.ts` | `otpSchema.test.ts` six-digit validation/no sensitive echo | unit/security | FE-FND-06,13 | done |
| `features/authentication/LoginPage.tsx` | App and Playwright citizen journey | integration/e2e | FE-FND-04,06,10,11,13 | done |
| `features/authentication/VerifyOtpPage.tsx` | App and Playwright citizen journey | integration/e2e | FE-FND-04,06,10,11,13 | done |
| `features/dashboard/dashboardMapper.ts` | `dashboardMapper.test.ts` action priority/field minimization | unit/privacy | FE-FND-08,13 | done |
| `features/dashboard/DashboardPage.tsx` | App/Playwright journey, action-required assertion, logout | integration/e2e | FE-FND-05,07–11 | done |
| `api/services.ts` | Typecheck plus `mockServices.test.ts` interface use | contract | FE-FND-12 | done |
| `api/mockServices.ts` | `mockServices.test.ts` opaque citizen session/action-first dashboard | unit/integration | FE-FND-04–08,12,13 | done |
| `api/normalizeServiceError.ts` | `normalizeServiceError.test.ts` categories/body exclusion/correlation sanitization | unit/security | FE-FND-06,13 | done |
| `i18n/index.ts`, `i18n/resources.ts` | `i18n.test.ts` exact English/Telugu key parity and non-empty copy | unit/localization | FE-FND-11 | done |
| Delivered application | `test/accessibility.test.tsx` structural axe scan (jsdom color contrast excluded; reviewed in browser) | accessibility | FE-FND-06,07,09–11,14 | done |
| Delivered application | `e2e/citizen-foundation.spec.ts` desktop/mobile journey, protected route, Telugu, overflow, console | e2e/security/responsive | FE-FND-04–11,13–15 | done |
| Delivered application | `e2e/visual-regression.spec.ts` reviewed English/Telugu desktop/mobile screenshots | visual | FE-FND-02,07,09–11,14,15 | done |
| Toolchain/config | `npm run typecheck`, `lint`, `test:run`, `build`, `e2e`, `verify` | verification | FE-FND-01,14,15 | done |

## Test layout

```text
frontend/src/
  app/App.test.tsx
  api/*.test.ts
  components/feedback/*.test.tsx
  features/authentication/*.test.ts
  features/dashboard/*.test.ts
  i18n/i18n.test.ts
  test/accessibility.test.tsx
frontend/e2e/
  citizen-foundation.spec.ts
  visual-regression.spec.ts
  visual-regression.spec.ts-snapshots/*.png
```

## Environments

- Vitest + React Testing Library under jsdom for unit/component/integration/accessibility checks.
- Typed deterministic mock services for frontend-only development.
- Playwright using installed Chrome in desktop and 320px projects.
- Vite production build with route-level lazy loading and Rolldown chunk groups.

## Exit status

- Every implemented production responsibility has real test or build evidence.
- Backend operation IDs/error codes and actual HttpOnly-cookie/CSRF integration remain GAP-015 and are not falsely marked covered.
- Manual screen-reader review and government copy approval remain QA activities, not Dev-suite claims.

