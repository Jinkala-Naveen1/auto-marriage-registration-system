import { describe, expect, test } from 'vitest'
import { csrfHeader, readCookie } from './csrf'

describe('readCookie', () => {
  test('selects an exact cookie name and decodes its value', () => {
    expect(readCookie('XAMRS_CSRF=wrong; AMRS_CSRF=right%20value', 'AMRS_CSRF')).toBe('right value')
  })

  test('returns undefined for empty or malformed cookie values', () => {
    expect(readCookie('', 'AMRS_CSRF')).toBeUndefined()
    expect(readCookie('AMRS_CSRF=%E0%A4%A', 'AMRS_CSRF')).toBeUndefined()
  })
})

describe('csrfHeader', () => {
  test('does not send CSRF on safe methods', () => {
    expect(csrfHeader('GET', 'AMRS_CSRF=secret')).toEqual({})
  })

  test('sends the readable CSRF cookie on unsafe methods', () => {
    expect(csrfHeader('POST', 'AMRS_CSRF=csrf-value')).toEqual({ 'X-CSRF-Token': 'csrf-value' })
  })

  test('does not manufacture a header when the cookie is absent', () => {
    expect(csrfHeader('DELETE', 'another=value')).toEqual({})
  })
})
