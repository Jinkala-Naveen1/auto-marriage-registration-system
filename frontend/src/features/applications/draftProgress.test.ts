import { describe, expect, test } from 'vitest'
import { completeDraft } from './applicationTestFixtures'
import { emptyDraft, mergeStep, nextStep, safeStep } from './draftProgress'

describe('wizard draft progress', () => {
  test('starts with two stable witness rows and the application step', () => {
    const draft = emptyDraft()
    expect(draft.progress).toEqual({ currentStep: 'APPLICATION', completedSections: [] })
    expect(draft.witnesses).toHaveLength(2)
    expect(draft.witnesses?.every((witness) => Boolean(witness.id))).toBe(true)
  })

  test('merges one section without discarding other saved sections', () => {
    const original = completeDraft()
    const updated = mergeStep(original, 'bride', { ...original.bride!, legalName: 'Anita Rao' })
    expect(updated.bride?.legalName).toBe('Anita Rao')
    expect(updated.groom).toEqual(original.groom)
    expect(updated.progress?.currentStep).toBe('GROOM')
    expect(updated.progress?.completedSections).toContain('BRIDE')
  })

  test('uses saved progress for unknown route segments', () => {
    const draft = completeDraft()
    draft.progress = { currentStep: 'MARRIAGE', completedSections: ['APPLICATION', 'BRIDE', 'GROOM'] }
    expect(safeStep('unknown', draft)).toBe('marriage')
    expect(nextStep('witnesses')).toBe('review')
  })
})
