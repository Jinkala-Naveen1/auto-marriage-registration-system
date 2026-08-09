import { Alert, Button, Card, CardContent, Chip, CircularProgress, Stack, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { Link, useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import type { CitizenApplicationSummary, Services } from '../../api/services'
import { mapDashboard } from './dashboardMapper'

export function DashboardPage({ services, onLogout }: { services: Services; onLogout: () => Promise<void> }) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const dashboard = useQuery({
    queryKey: ['citizen-dashboard'],
    queryFn: ({ signal }) => services.dashboard.getDashboard(signal),
    select: (result) => mapDashboard(result.applications),
  })
  const items: CitizenApplicationSummary[] | undefined = dashboard.data
  return <Stack spacing={3}>
    <Stack direction={{ xs: 'column', sm: 'row' }} sx={{ justifyContent: 'space-between', alignItems: { xs: 'stretch', sm: 'center' }, gap: 2 }}>
      <Typography component="h1" variant="h2">{t('dashboardTitle')}</Typography>
      <Stack direction={{ xs: 'column', sm: 'row' }} sx={{ gap: 1 }}>
        <Button onClick={() => void onLogout().then(() => navigate('/login', { replace: true }))}>{t('logout')}</Button>
        <Button component={Link} to="/citizen/applications/new" variant="contained">{t('startApplication')}</Button>
      </Stack>
    </Stack>
    {dashboard.isPending && <Stack direction="row" sx={{ alignItems: 'center', gap: 2 }} role="status"><CircularProgress size={26} /><Typography>{t('loading')}</Typography></Stack>}
    {dashboard.isError && <Alert severity="error" action={<Button onClick={() => void dashboard.refetch()}>{t('tryAgain')}</Button>}>{t('unknownError')}</Alert>}
    {items?.length === 0 && <Alert severity="info">{t('comingSoonBody')}</Alert>}
    {items && items.length > 0 && <Stack spacing={2} aria-label={t('applications')}>
      {items.map((item) => <Card key={item.applicationId} variant="outlined" sx={item.nextAction === 'correct' ? { borderColor: 'warning.main', borderWidth: 2 } : undefined}>
        <CardContent><Stack spacing={1}>
          <Stack direction="row" sx={{ justifyContent: 'space-between', gap: 2, alignItems: 'center' }}><Typography variant="h6">{item.applicationNumber}</Typography>{item.nextAction === 'correct' && <Chip color="warning" label={t('actionRequired')} />}</Stack>
          <Typography>{item.partyNames}</Typography>
          <Typography><strong>{t('status')}:</strong> {t(item.status === 'correction-required' ? 'correctionRequired' : 'submitted')}</Typography>
          <Typography><strong>{t('lastUpdated')}:</strong> {new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(new Date(item.lastUpdatedAt))}</Typography>
          <Typography><strong>{t('nextAction')}:</strong> {t(item.nextAction === 'correct' ? 'correctDetails' : 'wait')}</Typography>
        </Stack></CardContent>
      </Card>)}
    </Stack>}
  </Stack>
}
