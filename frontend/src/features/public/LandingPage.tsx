import { Button, Paper, Stack, Typography } from '@mui/material'
import { Link } from 'react-router-dom'
import { useTranslation } from 'react-i18next'

export function LandingPage() {
  const { t } = useTranslation()
  return <Paper sx={{ p: { xs: 3, md: 6 }, background: 'linear-gradient(145deg, #fff 0%, #e7f2f8 100%)' }}>
    <Stack spacing={3} sx={{ alignItems: 'flex-start' }}>
      <Typography component="h1" variant="h1">{t('landingTitle')}</Typography>
      <Typography component="p" variant="h6" color="text.secondary" sx={{ maxWidth: 650 }}>{t('landingBody')}</Typography>
      <Button component={Link} to="/login" variant="contained" size="large">{t('citizenLogin')}</Button>
    </Stack>
  </Paper>
}
