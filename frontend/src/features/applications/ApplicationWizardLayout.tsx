import { Alert, Button, CircularProgress, Paper, Stack, Typography } from '@mui/material'
import type { WizardStep } from '../../api/applicationModels'

export const STEP_LABELS: Record<WizardStep, string> = {
  application: 'Application details', bride: 'Bride details', groom: 'Groom details',
  marriage: 'Marriage details', witnesses: 'Witnesses', review: 'Review and submit',
}

export function ApplicationWizardLayout({ step, loading = false, error, onRetry, children }: {
  step: WizardStep
  loading?: boolean
  error?: boolean
  onRetry?: () => void
  children?: React.ReactNode
}) {
  return <Stack spacing={3}>
    <Typography component="h1" variant="h2">{STEP_LABELS[step]}</Typography>
    <Paper component="nav" aria-label="Application steps" variant="outlined" sx={{ p: 2 }}>
      <Stack component="ol" direction={{ xs: 'column', md: 'row' }} sx={{ m: 0, pl: 3, gap: 2 }}>
        {(Object.entries(STEP_LABELS) as [WizardStep, string][]).map(([value, label]) =>
          <li key={value} aria-label={label} aria-current={value === step ? 'step' : undefined}>{label}</li>)}
      </Stack>
    </Paper>
    {loading && <Stack direction="row" role="status" sx={{ gap: 2 }}><CircularProgress size={24} />Loading application…</Stack>}
    {error && <Alert severity="error" action={onRetry && <Button onClick={onRetry}>Try again</Button>}>Unable to load the application.</Alert>}
    {!loading && !error && children}
  </Stack>
}
