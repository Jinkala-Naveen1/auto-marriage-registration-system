import { describe, expect, test } from 'vitest'
import { otpSchema } from './otpSchema'

describe('otpSchema', () => {
  test('accepts exactly six digits', () => {
    expect(otpSchema.parse({ otp: '123456' })).toEqual({ otp: '123456' })
  })

  test('rejects non-digits without echoing the supplied value', () => {
    const result = otpSchema.safeParse({ otp: '12ab56' })
    expect(result.error?.issues[0]?.message).toBe('validation.otp')
    expect(JSON.stringify(result.error)).not.toContain('12ab56')
  })
})
