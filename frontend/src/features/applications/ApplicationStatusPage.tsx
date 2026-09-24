import { Alert, Button, Card, CardContent, CircularProgress, Stack, Typography } from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { Link, useLocation } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import type { ApplicationService, CitizenTimelineItem } from '../../api/applicationModels'

const eventKeys: Record<CitizenTimelineItem['eventType'], string> = {
  APPLICATION_CREATED: 'timelineCreated', APPLICATION_SUBMITTED: 'timelineSubmitted',
  CORRECTION_REQUESTED: 'timelineCorrection', APPLICATION_APPROVED: 'timelineApproved',
  APPLICATION_REJECTED: 'timelineRejected', STATUS_UPDATED: 'timelineUpdated',
}

export function ApplicationStatusPage({ applications, applicationId }: { applications: ApplicationService; applicationId: string }) {
  const { t } = useTranslation()
  const location = useLocation()
  const status = useQuery({
    queryKey: ['citizen-application-status', applicationId],
    queryFn: ({ signal }) => applications.getStatus(applicationId, signal), retry: 1,
  })
  return <Stack spacing={3}>
    {location.state?.submitted && <Alert severity="success" tabIndex={-1}>{t('submissionSuccess')}</Alert>}
    {status.isPending && <Stack direction="row" role="status" sx={{ gap: 2 }}><CircularProgress size={24} />{t('loadingStatus')}</Stack>}
    {status.isError && <Alert severity="error" action={<Button onClick={() => void status.refetch()}>{t('tryAgain')}</Button>}>{t('loadStatusError')}</Alert>}
    {status.data && <>
      <Typography component="h1" variant="h2">{t('applicationStatusTitle', { number: status.data.applicationNumber })}</Typography>
      <Alert severity="info">{status.data.status === 'SUBMITTED' ? t('submitted') : status.data.status}</Alert>
      <Stack component="ol" spacing={2} sx={{ listStyle: 'none', p: 0 }} aria-label={t('statusTimeline')}>
        {status.data.timeline.map((item) => <Card component="li" variant="outlined" key={`${item.eventType}-${item.occurredAt}`}>
          <CardContent><Typography variant="h6">{t(eventKeys[item.eventType])}</Typography>
            <Typography color="text.secondary">{new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(item.occurredAt))}</Typography>
          </CardContent>
        </Card>)}
      </Stack>
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
        <Button component={Link} to={`/citizen/applications/${applicationId}/details`}>{t('viewSubmittedApplication')}</Button>
        <Button component={Link} to="/citizen/dashboard">{t('backDashboard')}</Button>
      </Stack>
    </>}
  </Stack>
}
