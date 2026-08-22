import type { CitizenDraft } from '../../api/applicationModels'

export function completeDraft(): CitizenDraft {
  return {
    schemaVersion: 1,
    application: { applicationType: 'MARRIAGE_REGISTRATION', jurisdiction: 'Telangana', registrationOffice: 'Hyderabad Central' },
    bride: { legalName: 'Anita Rao', dateOfBirth: '1995-05-10', mobileNumber: '9876543210', identity: { type: 'DEMO_ID', value: 'BRIDE-1' }, address: { line1: '1 Main Road', city: 'Hyderabad', state: 'Telangana', postalCode: '500001' } },
    groom: { legalName: 'Ravi Kumar', dateOfBirth: '1993-03-12', mobileNumber: '9876543211', identity: { type: 'DEMO_ID', value: 'GROOM-1' }, address: { line1: '2 Main Road', city: 'Hyderabad', state: 'Telangana', postalCode: '500001' } },
    marriage: { marriageDate: '2026-08-01', place: 'Hyderabad', venue: 'Community Hall', category: 'CIVIL', jurisdiction: 'Telangana' },
    witnesses: [
      { id: '00000000-0000-0000-0000-000000000011', legalName: 'Witness One', mobileNumber: '9876543212' },
      { id: '00000000-0000-0000-0000-000000000012', legalName: 'Witness Two', mobileNumber: '9876543213' },
    ],
    progress: { currentStep: 'WITNESSES', completedSections: ['APPLICATION', 'BRIDE', 'GROOM', 'MARRIAGE', 'WITNESSES'] },
  }
}
