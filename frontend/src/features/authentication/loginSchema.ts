import { z } from 'zod'

export const loginSchema = z.object({
  mobileNumber: z.string().transform((value) => value.replace(/[\s+-]/g, '').replace(/^91(?=\d{10}$)/, '')).pipe(
    z.string().regex(/^[6-9]\d{9}$/, 'validation.mobile'),
  ),
})
