import { useEffect, useState } from 'react'
import { Alert, Button, Card, CardContent, Chip, CircularProgress, Stack, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { Link, useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import type { CitizenApplicationSummary, Services } from '../../api/services'
import { mapDashboard } from './dashboardMapper'
import { normalizeServiceError, type FrontendServiceError } from '../../api/normalizeServiceError'

const statusKeys = {
  draft: 'draftStatus', submitted: 'submitted', 'correction-required': 'correctionRequired',
  approved: 'approvedStatus', completed: 'completedStatus', unknown: 'unknownStatus',
} as const
const actionKeys = {
  continue: 'continueEditing', wait: 'wait', correct: 'correctDetails',
  'view-certificate': 'viewCertificate', unknown: 'unknownAction',
} as const

export function DashboardPage({ services, onLogout, onUnauthenticated }: { services: Services; onLogout: () => Promise<void>; onUnauthenticated: () => void }) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const dashboard = useQuery({
    queryKey: ['citizen-dashboard'],
    queryFn: ({ signal }) => services.dashboard.getDashboard(signal),
    select: (result) => mapDashboard(result.applications),
    retry: (failureCount, error) => normalizeServiceError(
      error as Parameters<typeof normalizeServiceError>[0],
    ).kind !== 'unauthenticated' && failureCount < 1,
  })
  const [logoutFailure, setLogoutFailure] = useState<FrontendServiceError>()
  const dashboardFailure = dashboard.error
    ? normalizeServiceError(dashboard.error as Parameters<typeof normalizeServiceError>[0])
    : undefined
  useEffect(() => {
    if (dashboardFailure?.kind === 'unauthenticated') onUnauthenticated()
  }, [dashboardFailure?.kind, onUnauthenticated])

  const logout = async () => {
    setLogoutFailure(undefined)
    try {
      await onLogout()
      navigate('/login', { replace: true })
    } catch (error) {
      setLogoutFailure(normalizeServiceError(error as Parameters<typeof normalizeServiceError>[0]))
    }
  }
  const items: CitizenApplicationSummary[] | undefined = dashboard.data
  return <Stack spacing={3}>
    <Stack direction={{ xs: 'column', sm: 'row' }} sx={{ justifyContent: 'space-between', alignItems: { xs: 'stretch', sm: 'center' }, gap: 2 }}>
      <Typography component="h1" variant="h2">{t('dashboardTitle')}</Typography>
      <Stack direction={{ xs: 'column', sm: 'row' }} sx={{ gap: 1 }}>
        <Button onClick={() => void logout()}>{t('logout')}</Button>
        <Button component={Link} to="/citizen/applications/new" variant="contained">{t('startApplication')}</Button>
      </Stack>
    </Stack>
    {logoutFailure && <Alert severity="error">{t(logoutFailure.kind === 'network' ? 'networkError' : 'unknownError')}</Alert>}
    {dashboard.isPending && <Stack direction="row" sx={{ alignItems: 'center', gap: 2 }} role="status"><CircularProgress size={26} /><Typography>{t('loading')}</Typography></Stack>}
    {dashboard.isError && dashboardFailure?.kind !== 'unauthenticated' && <Alert severity="error" action={<Button onClick={() => void dashboard.refetch()}>{t('tryAgain')}</Button>}>{t(dashboardFailure?.kind === 'network' ? 'networkError' : 'unknownError')}</Alert>}
    {items?.length === 0 && <Alert severity="info">{t('emptyApplications')}</Alert>}
    {items && items.length > 0 && <Stack spacing={2} aria-label={t('applications')}>
      {items.map((item) => <Card key={item.applicationId} variant="outlined" sx={item.nextAction === 'correct' ? { borderColor: 'warning.main', borderWidth: 2 } : undefined}>
        <CardContent><Stack spacing={1}>
          <Stack direction="row" sx={{ justifyContent: 'space-between', gap: 2, alignItems: 'center' }}><Typography variant="h6">{item.applicationNumber}</Typography>{item.nextAction === 'correct' && <Chip color="warning" label={t('actionRequired')} />}</Stack>
          <Typography>{item.partyNames}</Typography>
          <Typography><strong>{t('status')}:</strong> {t(statusKeys[item.status])}</Typography>
          <Typography><strong>{t('lastUpdated')}:</strong> {new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(new Date(item.lastUpdatedAt))}</Typography>
          <Typography><strong>{t('nextAction')}:</strong> {t(actionKeys[item.nextAction])}</Typography>
          {(item.nextAction === 'continue' || item.nextAction === 'correct') &&
            <Button component={Link} to={`/citizen/applications/${item.applicationId}/edit/${item.currentStep ?? 'application'}`} sx={{ alignSelf: 'flex-start' }}>
              {t(actionKeys[item.nextAction])}
            </Button>}
          {(item.nextAction === 'wait' || item.nextAction === 'view-certificate') &&
            <Button component={Link} to={`/citizen/applications/${item.applicationId}/status`} sx={{ alignSelf: 'flex-start' }}>
              {t('trackApplication')}
            </Button>}
          {item.status !== 'draft' && item.status !== 'unknown' &&
            <Button component={Link} to={`/citizen/applications/${item.applicationId}/details`} sx={{ alignSelf: 'flex-start' }}>
              {t('viewSubmittedApplication')}
            </Button>}
        </Stack></CardContent>
      </Card>)}
    </Stack>}
  </Stack>
}
