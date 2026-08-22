import { expect, test } from '@playwright/test'
import { installMockBackend } from './mockBackend'

test.beforeEach(async ({ page }) => installMockBackend(page))

test('landing page English visual baseline', async ({ page }) => {
  await page.goto('/')
  await expect(page.getByRole('heading', { name: 'Marriage Registration Services', exact: true })).toBeVisible()
  await expect(page.getByRole('button', { name: 'English' })).toBeVisible()
  await expect(page.getByRole('button', { name: 'తెలుగు' })).toBeVisible()
  const englishBox = await page.getByRole('button', { name: 'English' }).boundingBox()
  const teluguBox = await page.getByRole('button', { name: 'తెలుగు' }).boundingBox()
  expect(englishBox && teluguBox && englishBox.x + englishBox.width <= teluguBox.x).toBe(true)
  await expect(page).toHaveScreenshot('landing-en.png', { animations: 'disabled', fullPage: true })
})

test('landing page Telugu visual baseline', async ({ page }) => {
  await page.goto('/')
  await expect(page.getByRole('button', { name: 'English' })).toBeVisible()
  await page.getByRole('button', { name: 'తెలుగు' }).click()
  await expect(page.getByRole('heading', { name: 'వివాహ నమోదు సేవలు' })).toBeVisible()
  await expect(page).toHaveScreenshot('landing-te.png', { animations: 'disabled', fullPage: true })
})
