import type { CitizenDraft, WizardStep } from '../../api/applicationModels'
import type { components } from '../../api/generated/schema'

type Section = NonNullable<components['schemas']['DraftProgress']['currentStep']>
type EditableStep = Exclude<WizardStep, 'review'>
type CompletedSection = Exclude<Section, 'REVIEW'>
const SECTION_BY_STEP: Record<EditableStep, CompletedSection> = {
  application: 'APPLICATION', bride: 'BRIDE', groom: 'GROOM', marriage: 'MARRIAGE', witnesses: 'WITNESSES',
}
const STEP_BY_SECTION: Record<Section, WizardStep> = {
  APPLICATION: 'application', BRIDE: 'bride', GROOM: 'groom', MARRIAGE: 'marriage', WITNESSES: 'witnesses', REVIEW: 'review',
}
const ORDER: WizardStep[] = ['application', 'bride', 'groom', 'marriage', 'witnesses', 'review']

function witness(): components['schemas']['WitnessDraft'] {
  return { id: crypto.randomUUID(), legalName: '', mobileNumber: '', identity: { type: '', value: '' }, address: {} }
}

export function emptyParty(): components['schemas']['PartyDraft'] {
  return { legalName: '', dateOfBirth: '', mobileNumber: '', identity: { type: '', value: '' }, address: {} }
}

export function emptyDraft(): CitizenDraft {
  return {
    schemaVersion: 1,
    application: { applicationType: 'MARRIAGE_REGISTRATION', jurisdiction: '', registrationOffice: '' },
    bride: emptyParty(), groom: emptyParty(),
    marriage: { marriageDate: '', place: '', venue: '', category: '', jurisdiction: '' },
    witnesses: [witness(), witness()],
    progress: { currentStep: 'APPLICATION', completedSections: [] },
  }
}

export function nextStep(step: WizardStep): WizardStep {
  return ORDER[Math.min(ORDER.indexOf(step) + 1, ORDER.length - 1)]
}

export function previousStep(step: WizardStep): WizardStep {
  return ORDER[Math.max(ORDER.indexOf(step) - 1, 0)]
}

export function safeStep(value: string | undefined, draft: CitizenDraft): WizardStep {
  if (ORDER.includes(value as WizardStep)) return value as WizardStep
  return STEP_BY_SECTION[draft.progress?.currentStep ?? 'APPLICATION']
}

export function mergeStep(draft: CitizenDraft, step: Exclude<WizardStep, 'review'>, values: unknown): CitizenDraft {
  const section = SECTION_BY_STEP[step]
  const completed = new Set(draft.progress?.completedSections ?? [])
  completed.add(section)
  const following = nextStep(step)
  const currentStep: Section = following === 'review' ? 'REVIEW' : SECTION_BY_STEP[following]
  return {
    ...draft,
    [step]: values,
    progress: { currentStep, completedSections: Array.from(completed) },
  }
}
