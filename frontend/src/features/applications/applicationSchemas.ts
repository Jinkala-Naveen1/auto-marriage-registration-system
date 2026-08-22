import { z } from 'zod'

const required = (maximum: number) => z.string().trim().min(1, 'validation.required').max(maximum, 'validation.tooLong')
const optional = (maximum: number) => z.string().trim().max(maximum, 'validation.tooLong').optional().or(z.literal(''))
const isoDate = z.string().regex(/^\d{4}-\d{2}-\d{2}$/, 'validation.date')
const mobile = z.string().regex(/^\d{10}$/, 'validation.mobile').optional().or(z.literal(''))

export const addressSchema = z.object({
  line1: optional(300), line2: optional(300), city: optional(100), state: optional(100), postalCode: optional(12),
})
export const identitySchema = z.object({ type: optional(100), value: optional(100) })
export const applicationSchema = z.object({
  applicationType: required(100), jurisdiction: required(100), registrationOffice: required(100),
})
export const partySchema = z.object({
  legalName: required(200), dateOfBirth: isoDate, mobileNumber: mobile,
  identity: identitySchema.optional(), address: addressSchema.optional(),
})
export const marriageSchema = z.object({
  marriageDate: isoDate, place: required(300), venue: required(300), category: optional(100), jurisdiction: optional(100),
})
export const witnessSchema = z.object({
  id: z.string().uuid(), legalName: required(200), mobileNumber: mobile,
  identity: identitySchema.optional(), address: addressSchema.optional(),
})
export const witnessesSchema = z.array(witnessSchema).min(2, 'validation.minimumWitnesses')

function ageOn(birth: string, event: string): number {
  const born = new Date(`${birth}T00:00:00Z`)
  const at = new Date(`${event}T00:00:00Z`)
  let age = at.getUTCFullYear() - born.getUTCFullYear()
  if (at.getUTCMonth() < born.getUTCMonth()
      || (at.getUTCMonth() === born.getUTCMonth() && at.getUTCDate() < born.getUTCDate())) age--
  return age
}

export const finalDraftSchema = z.object({
  schemaVersion: z.literal(1), application: applicationSchema, bride: partySchema, groom: partySchema,
  marriage: marriageSchema, witnesses: witnessesSchema, progress: z.unknown().optional(),
}).superRefine((draft, context) => {
  for (const party of ['bride', 'groom'] as const) {
    if (ageOn(draft[party].dateOfBirth, draft.marriage.marriageDate) < 18) {
      context.addIssue({ code: z.ZodIssueCode.custom, path: [party, 'dateOfBirth'], message: 'validation.adultOnMarriageDate' })
    }
  }
})
