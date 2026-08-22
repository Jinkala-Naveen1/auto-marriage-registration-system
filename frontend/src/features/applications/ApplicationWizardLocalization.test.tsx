import { render, screen } from '@testing-library/react'
import { afterEach, expect, test } from 'vitest'
import { AppProviders } from '../../app/providers/AppProviders'
import i18n from '../../i18n'
import { ApplicationWizardLayout } from './ApplicationWizardLayout'

afterEach(async () => i18n.changeLanguage('en'))

test('renders wizard navigation and status copy in Telugu', async () => {
  await i18n.changeLanguage('te')
  render(<AppProviders><ApplicationWizardLayout step="marriage" loading /></AppProviders>)
  expect(screen.getByRole('heading', { name: 'వివాహ వివరాలు' })).toBeVisible()
  expect(screen.getByRole('navigation', { name: 'దరఖాస్తు దశలు' })).toBeVisible()
  expect(screen.getByRole('status')).toHaveTextContent('దరఖాస్తు లోడ్ అవుతోంది')
})
