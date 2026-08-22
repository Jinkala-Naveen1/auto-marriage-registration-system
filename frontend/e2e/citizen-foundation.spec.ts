import { expect, test } from '@playwright/test'
import { installMockBackend } from './mockBackend'

test.beforeEach(async ({ page }) => installMockBackend(page))

test('citizen creates and submits a complete marriage application', async ({ page }) => {
  test.setTimeout(60_000)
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
  await expect(page.getByRole('heading', { name: 'Application details' })).toBeVisible()
  await page.getByLabel('Jurisdiction').fill('Hyderabad')
  await page.getByLabel('Registration office').fill('Central Registration Office')
  await page.getByRole('button', { name: 'Save and continue' }).click()

  await page.getByLabel('Bride legal name').fill('Anjali Rao')
  await page.getByLabel('Bride date of birth').fill('1995-01-10')
  await page.getByLabel('Bride mobile number').fill('9876543210')
  await page.getByRole('button', { name: 'Save and continue' }).click()

  await page.getByLabel('Groom legal name').fill('Ravi Kumar')
  await page.getByLabel('Groom date of birth').fill('1993-02-11')
  await page.getByLabel('Groom mobile number').fill('9876543211')
  await page.getByRole('button', { name: 'Save and continue' }).click()

  await page.getByLabel('Marriage date').fill('2026-08-01')
  await page.getByLabel('Marriage place').fill('Hyderabad')
  await page.getByLabel('Marriage venue').fill('Community Hall')
  await page.getByRole('button', { name: 'Save and continue' }).click()

  await page.getByLabel('Witness 1 legal name').fill('Sita Devi')
  await page.getByLabel('Witness 1 mobile number').fill('9876543212')
  await page.getByLabel('Witness 1 identity type').fill('AADHAAR')
  await page.getByLabel('Witness 1 identity value').fill('WITNESS-1')
  await page.getByLabel('Witness 1 address line 1').fill('Road 1')
  await page.getByLabel('Witness 2 legal name').fill('Arun Rao')
  await page.getByLabel('Witness 2 mobile number').fill('9876543213')
  await page.getByLabel('Witness 2 identity type').fill('AADHAAR')
  await page.getByLabel('Witness 2 identity value').fill('WITNESS-2')
  await page.getByLabel('Witness 2 address line 1').fill('Road 2')
  await page.getByRole('button', { name: 'Save and continue' }).click()

  const filenames = ['bride-id.pdf', 'groom-id.pdf', 'bride-age.pdf', 'groom-age.pdf', 'address.pdf', 'marriage.pdf']
  const inputs = page.getByRole('textbox', { name: /filename/i })
  for (let index = 0; index < filenames.length; index += 1) {
    await inputs.nth(index).fill(filenames[index])
    await page.getByRole('button', { name: /^Save / }).nth(index).click()
  }
  await page.getByLabel('I confirm the information is accurate').check()
  await page.getByLabel('I confirm both parties consent').check()
  await page.getByRole('button', { name: 'Submit application' }).click()
  await expect(page.getByRole('heading', { name: 'Citizen dashboard' })).toBeVisible()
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
