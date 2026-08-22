import { describe, expect, test } from 'vitest'
import { completeDraft } from './applicationTestFixtures'
import { applicationSchema, finalDraftSchema, partySchema, witnessesSchema } from './applicationSchemas'

describe('citizen application validation', () => {
  test('requires application jurisdiction and registration office', () => {
    expect(applicationSchema.safeParse({ applicationType: 'MARRIAGE_REGISTRATION', jurisdiction: '', registrationOffice: '' }).success).toBe(false)
    expect(applicationSchema.safeParse({ applicationType: 'MARRIAGE_REGISTRATION', jurisdiction: 'Telangana', registrationOffice: 'Hyderabad Central' }).success).toBe(true)
  })

  test('validates legal name, birth date, and optional ten-digit mobile', () => {
    expect(partySchema.safeParse({ legalName: '', dateOfBirth: '', mobileNumber: '123' }).success).toBe(false)
    expect(partySchema.safeParse({ legalName: 'Anita Rao', dateOfBirth: '1995-05-10', mobileNumber: '9876543210' }).success).toBe(true)
  })

  test('requires at least two named witnesses', () => {
    expect(witnessesSchema.safeParse([{ id: crypto.randomUUID(), legalName: 'One' }]).success).toBe(false)
    expect(witnessesSchema.safeParse([
      { id: crypto.randomUUID(), legalName: 'One' },
      { id: crypto.randomUUID(), legalName: 'Two' },
    ]).success).toBe(true)
  })

  test('requires both parties to be adults on the marriage date', () => {
    const draft = completeDraft()
    draft.bride!.dateOfBirth = '2010-01-01'
    draft.marriage!.marriageDate = '2026-01-01'
    const result = finalDraftSchema.safeParse(draft)
    expect(result.success).toBe(false)
    if (!result.success) expect(result.error.issues.map((issue) => issue.message)).toContain('validation.adultOnMarriageDate')
  })
})
