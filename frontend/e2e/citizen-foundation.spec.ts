import { expect, test } from '@playwright/test'
import { installMockBackend } from './mockBackend'

test.beforeEach(async ({ page }) => installMockBackend(page))

test('citizen completes the deterministic login journey and reaches coming soon', async ({ page }) => {
  const consoleErrors: string[] = []
  page.on('console', (message) => { if (message.type() === 'error') consoleErrors.push(message.text()) })
  await page.goto('/')
  await expect(page.getByRole('heading', { name: 'Marriage Registration Services', exact: true })).toBeVisible()
  await page.getByRole('link', { name: 'Citizen login' }).click()
  await page.getByLabel('Mobile number').fill('9876543210')
  await page.getByRole('button', { name: 'Send OTP' }).click()
  await page.getByLabel('One-time password').fill('123456')
  await page.getByRole('button', { name: 'Verify and continue' }).click()
  await expect(page.getByRole('heading', { name: 'Citizen dashboard' })).toBeVisible()
  await expect(page.getByText('Action required')).toBeVisible()
  await page.getByRole('link', { name: 'Start new application' }).click()
  await expect(page.getByRole('heading', { name: 'Applications are coming soon' })).toBeVisible()
  expect(consoleErrors.filter((message) => !message.includes('401 (Unauthorized)'))).toEqual([])
})

test('anonymous dashboard is protected and Telugu content fits the mobile viewport', async ({ page }) => {
  await page.goto('/citizen/dashboard')
  await expect(page).toHaveURL(/\/login$/)
  await page.goto('/')
  await page.getByRole('button', { name: 'తెలుగు' }).click()
  await expect(page.getByRole('heading', { name: 'వివాహ నమోదు సేవలు' })).toBeVisible()
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth > document.documentElement.clientWidth)
  expect(overflow).toBe(false)
})
