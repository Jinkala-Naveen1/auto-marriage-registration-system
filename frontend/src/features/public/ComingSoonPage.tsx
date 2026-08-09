import { Button, Paper, Stack, Typography } from '@mui/material'
import { Link } from 'react-router-dom'
import { useTranslation } from 'react-i18next'

export function ComingSoonPage() {
  const { t } = useTranslation()
  return <Paper sx={{ p: { xs: 3, sm: 6 }, textAlign: 'center' }}><Stack spacing={3} sx={{ alignItems: 'center' }}>
    <Typography component="h1" variant="h2">{t('comingSoonTitle')}</Typography>
    <Typography color="text.secondary" sx={{ maxWidth: 600 }}>{t('comingSoonBody')}</Typography>
    <Button component={Link} to="/citizen/dashboard" variant="contained">{t('backDashboard')}</Button>
  </Stack></Paper>
}
