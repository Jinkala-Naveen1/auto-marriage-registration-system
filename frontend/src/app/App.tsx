import { lazy, Suspense, useMemo, useState } from 'react'
import { Alert, CircularProgress, Stack } from '@mui/material'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { createMockServices } from '../api/mockServices'
import { AppProviders } from './providers/AppProviders'
import { AppLayout } from '../components/layout/AppLayout'
import { LandingPage } from '../features/public/LandingPage'
import { AppErrorBoundary } from '../components/feedback/AppErrorBoundary'

const LoginPage = lazy(() => import('../features/authentication/LoginPage').then((module) => ({ default: module.LoginPage })))
const VerifyOtpPage = lazy(() => import('../features/authentication/VerifyOtpPage').then((module) => ({ default: module.VerifyOtpPage })))
const DashboardPage = lazy(() => import('../features/dashboard/DashboardPage').then((module) => ({ default: module.DashboardPage })))
const ComingSoonPage = lazy(() => import('../features/public/ComingSoonPage').then((module) => ({ default: module.ComingSoonPage })))

function ProtectedRoute({ authenticated, children }: { authenticated: boolean | null; children: React.ReactNode }) {
  const { t } = useTranslation()
  if (authenticated === null) return <Stack direction="row" sx={{ gap: 2 }} role="status"><CircularProgress size={24} />{t('loading')}</Stack>
  if (!authenticated) return <Navigate to="/login" replace />
  return children
}

function AppRoutes() {
  const { t } = useTranslation()
  const services = useMemo(() => createMockServices(), [])
  const [authenticated, setAuthenticated] = useState<boolean | null>(false)
  return <AppErrorBoundary fallback={<Alert severity="error"><h1>{t('unknownError')}</h1></Alert>}><Suspense fallback={<Stack direction="row" sx={{ gap: 2 }} role="status"><CircularProgress size={24} />Loading…</Stack>}><Routes>
    <Route element={<AppLayout />}>
      <Route index element={<LandingPage />} />
      <Route path="login" element={<LoginPage services={services} />} />
      <Route path="verify-otp" element={<VerifyOtpPage services={services} onAuthenticated={() => setAuthenticated(true)} />} />
      <Route path="citizen/dashboard" element={<ProtectedRoute authenticated={authenticated}><DashboardPage services={services} onLogout={async () => { await services.authentication.logout(); setAuthenticated(false) }} /></ProtectedRoute>} />
      <Route path="citizen/applications/new" element={<ProtectedRoute authenticated={authenticated}><ComingSoonPage /></ProtectedRoute>} />
      <Route path="*" element={<Alert severity="warning">Page not found</Alert>} />
    </Route>
  </Routes></Suspense></AppErrorBoundary>
}

export function App() {
  return <AppProviders><BrowserRouter><AppRoutes /></BrowserRouter></AppProviders>
}
