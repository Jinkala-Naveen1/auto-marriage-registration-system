import { describe, expect, test } from 'vitest'
import { loginSchema } from './loginSchema'

describe('loginSchema', () => {
  test('normalizes a valid Indian mobile number', () => {
    expect(loginSchema.parse({ mobileNumber: '+91 98765 43210' })).toEqual({ mobileNumber: '9876543210' })
  })

  test('returns a translation key for an invalid mobile number', () => {
    expect(loginSchema.safeParse({ mobileNumber: '123' }).error?.issues[0]?.message).toBe('validation.mobile')
  })
})
