import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import { axe } from 'vitest-axe'
import { App } from '../app/App'

beforeEach(() => {
  window.history.pushState({}, '', '/')
  window.localStorage.clear()
})

test('offers a keyboard skip link to the main content', async () => {
  const user = userEvent.setup()
  render(<App />)
  await user.tab()
  const skipLink = screen.getByRole('link', { name: /skip to main content/i })
  expect(skipLink).toHaveFocus()
  await user.keyboard('{Enter}')
  expect(screen.getByRole('main')).toHaveFocus()
})

test('moves focus to the new page heading after client navigation', async () => {
  const user = userEvent.setup()
  render(<App />)
  await user.click(screen.getByRole('link', { name: /citizen login/i }))
  expect(await screen.findByRole('heading', { name: /^citizen login$/i })).toHaveFocus()
})

test('has no automated accessibility violations on the landing page', async () => {
  const { container } = render(<App />)
  const result = await axe(container, { rules: { 'color-contrast': { enabled: false } } })
  expect(result.violations).toEqual([])
})
