import { AppBar, Box, Container, Link as MuiLink, Stack, Toolbar, Typography } from '@mui/material'
import { Link, Outlet } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { LanguageSwitcher } from '../navigation/LanguageSwitcher'
import { FocusOnNavigation } from '../navigation/FocusOnNavigation'

export function AppLayout() {
  const { t } = useTranslation()
  return <Box sx={{ minHeight: '100dvh', bgcolor: 'background.default' }}>
    <MuiLink href="#main-content" onClick={() => document.getElementById('main-content')?.focus()} sx={{ position: 'fixed', left: 8, top: 8, zIndex: 2000, bgcolor: 'background.paper', p: 1.5, transform: 'translateY(-150%)', '&:focus': { transform: 'translateY(0)' } }}>{t('skipMain')}</MuiLink>
    <AppBar position="static" elevation={0}>
      <Toolbar><Stack direction="row" sx={{ alignItems: 'center', justifyContent: 'space-between', width: '100%', gap: 2 }}>
        <MuiLink component={Link} to="/" color="inherit" underline="none"><Typography sx={{ fontWeight: 800 }}>{t('brand')}</Typography></MuiLink>
        <LanguageSwitcher />
      </Stack></Toolbar>
    </AppBar>
    <FocusOnNavigation />
    <Container id="main-content" tabIndex={-1} component="main" maxWidth="md" sx={{ py: { xs: 4, md: 7 } }}><Outlet /></Container>
  </Box>
}
