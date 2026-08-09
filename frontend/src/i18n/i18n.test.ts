import { expect, test } from 'vitest'
import { en, te } from './resources'

test('English and Telugu expose identical complete keys', () => {
  expect(Object.keys(te).sort()).toEqual(Object.keys(en).sort())
  expect(Object.values(te).every((value) => value.trim().length > 0)).toBe(true)
})
