import { render, screen } from '@testing-library/react'
import type { ReactNode } from 'react'
import { expect, test, vi } from 'vitest'
import { AppErrorBoundary } from './AppErrorBoundary'

function Broken(): ReactNode { throw new Error('sensitive raw failure') }

test('replaces a render failure with caller-supplied safe localized recovery', () => {
  vi.spyOn(console, 'error').mockImplementation(() => undefined)
  render(<AppErrorBoundary fallback={<h1>Safe recovery message</h1>}><Broken /></AppErrorBoundary>)
  expect(screen.getByRole('heading', { name: 'Safe recovery message' })).toBeInTheDocument()
  expect(screen.queryByText(/sensitive raw failure/i)).not.toBeInTheDocument()
})
