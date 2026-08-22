import { expect, test } from '@playwright/test'

test.describe.configure({ mode: 'serial' })

test('citizen login, reload, dashboard, logout, and route protection use the live backend', async ({ page, context }) => {
  const consoleErrors: string[] = []
  page.on('console', (message) => { if (message.type() === 'error') consoleErrors.push(message.text()) })

  await page.goto('/citizen/dashboard')
  await expect(page).toHaveURL(/\/login$/)

  await page.getByLabel('Mobile number').fill(`98${Date.now().toString().slice(-8)}`)
  await page.getByRole('button', { name: 'Send OTP' }).click()
  await page.getByLabel('One-time password').fill('123456')
  await page.getByRole('button', { name: 'Verify and continue' }).click()
  await expect(page.getByRole('heading', { name: 'Citizen dashboard' })).toBeVisible()

  await page.reload()
  await expect(page.getByRole('heading', { name: 'Citizen dashboard' })).toBeVisible()
  await expect(page.getByText(/marriage application wizard|MAR-/i).first()).toBeVisible()

  const cookies = await context.cookies()
  expect(cookies.find((cookie) => cookie.name === 'AMRS_SESSION')?.httpOnly).toBe(true)
  expect(cookies.find((cookie) => cookie.name === 'AMRS_CSRF')?.httpOnly).toBe(false)

  await page.getByRole('button', { name: 'Log out' }).click()
  await expect(page).toHaveURL(/\/login$/)
  expect((await context.cookies()).filter((cookie) => ['AMRS_SESSION', 'AMRS_CSRF'].includes(cookie.name))).toEqual([])

  await page.goto('/citizen/dashboard')
  await expect(page).toHaveURL(/\/login$/)
  expect(consoleErrors.join('\n')).not.toMatch(/123456|AMRS_SESSION|AMRS_CSRF/i)
})
