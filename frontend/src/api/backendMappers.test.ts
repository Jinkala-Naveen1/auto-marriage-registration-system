import { describe, expect, test } from 'vitest'
import { mapApplicationSummary, mapSession } from './backendMappers'

describe('mapSession', () => {
  test('maps citizens without exposing transport credentials', () => {
    expect(mapSession({ userId: 'id', mobileNumber: '9876543210', role: 'CITIZEN', clientType: 'WEB', token: 'must-not-leak' }))
      .toEqual({ kind: 'citizen' })
  })

  test('rejects non-citizen browser roles', () => {
    expect(mapSession({ role: 'REGISTRAR', clientType: 'WEB' })).toEqual({ kind: 'forbidden-role' })
  })
})

describe('mapApplicationSummary', () => {
  test('maps backend status, party names, and correction action', () => {
    expect(mapApplicationSummary({
      id: 'application-id', applicationNumber: 'MAR-1', status: 'CORRECTION_REQUESTED',
      brideName: 'Anjali', groomName: 'Ravi', updatedAt: '2026-08-22T09:00:00Z', nextAction: 'CONTINUE_EDITING', currentStep: 'MARRIAGE', version: 1,
    })).toEqual({
      applicationId: 'application-id', applicationNumber: 'MAR-1', applicationType: 'Marriage registration',
      partyNames: 'Anjali & Ravi', status: 'correction-required', lastUpdatedAt: '2026-08-22T09:00:00Z', nextAction: 'correct', currentStep: 'marriage',
    })
  })

  test('degrades unknown enums to safe generic states', () => {
    expect(mapApplicationSummary({ id: 'id', applicationNumber: 'MAR-2', status: 'FUTURE', updatedAt: '2026-08-22T09:00:00Z', nextAction: 'FUTURE', currentStep: 'FUTURE', version: 1 }))
      .toMatchObject({ status: 'unknown', nextAction: 'unknown' })
  })

  test('maps a completed draft to the review resume step', () => {
    expect(mapApplicationSummary({ id: 'id', applicationNumber: 'MAR-3', status: 'DRAFT', updatedAt: '2026-08-22T09:00:00Z', nextAction: 'CONTINUE_EDITING', currentStep: 'REVIEW', version: 1 }))
      .toMatchObject({ currentStep: 'review' })
  })

  test('rejects missing identity and malformed dates', () => {
    expect(() => mapApplicationSummary({ applicationNumber: 'MAR-2', updatedAt: 'invalid' } as never))
      .toThrow('Backend request failed')
  })
})
