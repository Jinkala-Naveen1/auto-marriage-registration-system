# DEV-006 specification — Frontend-backend integration

## Status

Complete on 2026-08-22.

## Scope

Connect the delivered React citizen foundation to the DEV-005 Spring API without expanding
the frontend into the application wizard. Generate TypeScript types from the executable OpenAPI
document, keep transport DTOs behind stable service models, restore browser sessions before
protected routing, and present localized recoverable failures.

## Acceptance criteria

- The generated contract matches the checked-in backend OpenAPI document.
- Browser requests include credentials; authenticated unsafe requests echo the readable CSRF
  cookie, while public OTP requests remain exempt.
- Login, OTP verification, session reload, dashboard summaries, logout, and anonymous route
  protection use the canonical backend endpoints.
- Web credentials never enter response models, Web Storage, URLs, or displayed/logged errors.
- Desktop/mobile deterministic journeys and a live Spring/PostgreSQL journey pass.
- The application wizard remains explicitly unavailable.

## Non-goals

Production OTP/identity-provider approval, wizard implementation, legal certificate issuance,
government integrations, payments, biometrics, OCR, and digital signing are excluded.
