import { lazy, Suspense, useMemo } from 'react'
import { Alert, Button, CircularProgress, Stack } from '@mui/material'
import { BrowserRouter, Navigate, Route, Routes, useParams } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { createBackendServices } from '../api/backendServices'
import type { Services } from '../api/services'
import { AppProviders } from './providers/AppProviders'
import { AppLayout } from '../components/layout/AppLayout'
import { LandingPage } from '../features/public/LandingPage'
import { AppErrorBoundary } from '../components/feedback/AppErrorBoundary'

const LoginPage = lazy(() => import('../features/authentication/LoginPage').then((module) => ({ default: module.LoginPage })))
const VerifyOtpPage = lazy(() => import('../features/authentication/VerifyOtpPage').then((module) => ({ default: module.VerifyOtpPage })))
const DashboardPage = lazy(() => import('../features/dashboard/DashboardPage').then((module) => ({ default: module.DashboardPage })))
const ApplicationWizardPage = lazy(() => import('../features/applications/ApplicationWizardPage').then((module) => ({ default: module.ApplicationWizardPage })))
const ApplicationStatusPage = lazy(() => import('../features/applications/ApplicationStatusPage').then((module) => ({ default: module.ApplicationStatusPage })))
const SubmittedApplicationDetailsPage = lazy(() => import('../features/applications/SubmittedApplicationDetailsPage').then((module) => ({ default: module.SubmittedApplicationDetailsPage })))

import { useSessionController, type SessionPhase } from './session/useSessionController'

function ProtectedRoute({ phase, onRetry, children }: { phase: SessionPhase; onRetry: () => void; children: React.ReactNode }) {
  const { t } = useTranslation()
  if (phase === 'checking') return <Stack direction="row" sx={{ gap: 2 }} role="status"><CircularProgress size={24} />{t('loading')}</Stack>
  if (phase === 'error') return <Alert severity="error" action={<Button onClick={onRetry}>{t('tryAgain')}</Button>}>{t('sessionRestoreError')}</Alert>
  if (phase === 'anonymous') return <Navigate to="/login" replace />
  return children
}

function AppRoutes({ services }: { services: Services }) {
  const { t } = useTranslation()
  const session = useSessionController(services.authentication)
  return <AppErrorBoundary fallback={<Alert severity="error"><h1>{t('unknownError')}</h1></Alert>}><Suspense fallback={<Stack direction="row" sx={{ gap: 2 }} role="status"><CircularProgress size={24} />Loading…</Stack>}><Routes>
    <Route element={<AppLayout />}>
      <Route index element={<LandingPage />} />
      <Route path="login" element={<LoginPage services={services} />} />
      <Route path="verify-otp" element={<VerifyOtpPage services={services} onAuthenticated={session.authenticated} />} />
      <Route path="citizen/dashboard" element={<ProtectedRoute phase={session.phase} onRetry={() => void session.restore()}><DashboardPage services={services} onLogout={async () => { await services.authentication.logout(); session.unauthenticated() }} onUnauthenticated={session.unauthenticated} /></ProtectedRoute>} />
      <Route path="citizen/applications/new" element={<ProtectedRoute phase={session.phase} onRetry={() => void session.restore()}>{services.applications ? <ApplicationWizardPage key="new-application" applications={services.applications} mode="new" onUnauthenticated={session.unauthenticated} /> : <Alert severity="error">Application service unavailable</Alert>}</ProtectedRoute>} />
      <Route path="citizen/applications/:applicationId/edit/:step" element={<ProtectedRoute phase={session.phase} onRetry={() => void session.restore()}>{services.applications ? <ApplicationWizardPage key="edit-application" applications={services.applications} mode="edit" onUnauthenticated={session.unauthenticated} /> : <Alert severity="error">Application service unavailable</Alert>}</ProtectedRoute>} />
      <Route path="citizen/applications/:applicationId/status" element={<ProtectedRoute phase={session.phase} onRetry={() => void session.restore()}>{services.applications ? <ApplicationStatusRoute applications={services.applications} /> : <Alert severity="error">Application service unavailable</Alert>}</ProtectedRoute>} />
      <Route path="citizen/applications/:applicationId/details" element={<ProtectedRoute phase={session.phase} onRetry={() => void session.restore()}>{services.applications ? <SubmittedApplicationDetailsRoute applications={services.applications} onUnauthenticated={session.unauthenticated} /> : <Alert severity="error">Application service unavailable</Alert>}</ProtectedRoute>} />
      <Route path="*" element={<Alert severity="warning">Page not found</Alert>} />
    </Route>
  </Routes></Suspense></AppErrorBoundary>
}

function ApplicationStatusRoute({ applications }: { applications: import('../api/applicationModels').ApplicationService }) {
  const { applicationId = '' } = useParams<{ applicationId: string }>()
  return <ApplicationStatusPage applications={applications} applicationId={applicationId} />
}

function SubmittedApplicationDetailsRoute({ applications, onUnauthenticated }: {
  applications: import('../api/applicationModels').ApplicationService
  onUnauthenticated: () => void
}) {
  const { applicationId = '' } = useParams<{ applicationId: string }>()
  return <SubmittedApplicationDetailsPage applications={applications} applicationId={applicationId} onUnauthenticated={onUnauthenticated} />
}

export function App({ services }: { services?: Services }) {
  const runtimeServices = useMemo(() => services ?? createBackendServices(), [services])
  return <AppProviders><BrowserRouter><AppRoutes services={runtimeServices} /></BrowserRouter></AppProviders>
}
