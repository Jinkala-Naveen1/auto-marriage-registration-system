import type { PropsWithChildren } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import { describe, expect, test, vi } from 'vitest'
import type { AuthenticationService } from '../../api/services'
import { useSessionController } from './useSessionController'

function wrapper(queryClient: QueryClient) {
  return function Wrapper({ children }: PropsWithChildren) {
    return <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  }
}

function authentication(getSession: AuthenticationService['getSession']): AuthenticationService {
  return {
    getSession,
    requestOtp: vi.fn(),
    verifyOtp: vi.fn(),
    logout: vi.fn(),
  }
}

describe('useSessionController', () => {
  test('keeps checking until session restoration authenticates the citizen', async () => {
    let resolve!: (value: { kind: 'citizen' }) => void
    const restored = new Promise<{ kind: 'citizen' }>((done) => { resolve = done })
    const result = renderHook(() => useSessionController(authentication(() => restored)), {
      wrapper: wrapper(new QueryClient()),
    })
    expect(result.result.current.phase).toBe('checking')

    resolve({ kind: 'citizen' })
    await waitFor(() => expect(result.result.current.phase).toBe('authenticated'))
  })

  test('treats anonymous and forbidden roles as unauthenticated', async () => {
    const service = authentication(async () => ({ kind: 'forbidden-role' }))
    const result = renderHook(() => useSessionController(service), {
      wrapper: wrapper(new QueryClient()),
    })
    await waitFor(() => expect(result.result.current.phase).toBe('anonymous'))
  })

  test('clears citizen queries when the session becomes unauthenticated', async () => {
    const queryClient = new QueryClient()
    queryClient.setQueryData(['citizen-dashboard'], { applications: [] })
    const service = authentication(async () => ({ kind: 'citizen' }))
    const result = renderHook(() => useSessionController(service), {
      wrapper: wrapper(queryClient),
    })
    await waitFor(() => expect(result.result.current.phase).toBe('authenticated'))

    act(() => result.result.current.unauthenticated())

    expect(result.result.current.phase).toBe('anonymous')
    expect(queryClient.getQueryData(['citizen-dashboard'])).toBeUndefined()
  })

  test('keeps restoration failures distinct from an anonymous session and retries', async () => {
    const getSession = vi.fn<AuthenticationService['getSession']>()
      .mockRejectedValue(new TypeError('offline'))
    const service = authentication(getSession)
    const result = renderHook(() => useSessionController(service), {
      wrapper: wrapper(new QueryClient()),
    })
    await waitFor(() => expect(result.result.current.phase).toBe('error'))

    getSession.mockResolvedValue({ kind: 'citizen' })
    await act(() => result.result.current.restore())
    expect(result.result.current.phase).toBe('authenticated')
  })
})
