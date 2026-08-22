import { Alert, Button, CircularProgress, Paper, Stack, Typography } from '@mui/material'
import type { WizardStep } from '../../api/applicationModels'
import { useTranslation } from 'react-i18next'

const STEP_KEYS: Record<WizardStep, string> = {
  application: 'wizardApplication', bride: 'wizardBride', groom: 'wizardGroom',
  marriage: 'wizardMarriage', witnesses: 'wizardWitnesses', review: 'wizardReview',
}

export function ApplicationWizardLayout({ step, loading = false, error, onRetry, children }: {
  step: WizardStep
  loading?: boolean
  error?: boolean
  onRetry?: () => void
  children?: React.ReactNode
}) {
  const { t } = useTranslation()
  const labels = Object.fromEntries(Object.entries(STEP_KEYS).map(([value, key]) => [value, t(key)])) as Record<WizardStep, string>
  return <Stack spacing={3}>
    <Typography component="h1" variant="h2">{labels[step]}</Typography>
    <Paper component="nav" aria-label={t('applicationSteps')} variant="outlined" sx={{ p: 2 }}>
      <Stack component="ol" direction={{ xs: 'column', md: 'row' }} sx={{ m: 0, pl: 3, gap: 2 }}>
        {(Object.entries(labels) as [WizardStep, string][]).map(([value, label]) =>
          <li key={value} aria-label={label} aria-current={value === step ? 'step' : undefined}>{label}</li>)}
      </Stack>
    </Paper>
    {loading && <Stack direction="row" role="status" sx={{ gap: 2 }}><CircularProgress size={24} />{t('loadingApplication')}</Stack>}
    {error && <Alert severity="error" action={onRetry && <Button onClick={onRetry}>{t('tryAgain')}</Button>}>{t('loadApplicationError')}</Alert>}
    {!loading && !error && children}
  </Stack>
}
