import { Button, Stack } from '@mui/material'
import { useTranslation } from 'react-i18next'
import { changeLanguage } from '../../i18n'

export function LanguageSwitcher() {
  const { t, i18n } = useTranslation()
  const buttonStyle = (active: boolean) => active
    ? { bgcolor: 'common.white', color: 'primary.main', borderColor: 'common.white', '&:hover': { bgcolor: 'grey.100' } }
    : { color: 'common.white', borderColor: 'rgba(255,255,255,0.75)', '&:hover': { borderColor: 'common.white', bgcolor: 'rgba(255,255,255,0.1)' } }
  return <Stack direction="row" role="group" aria-label={t('language')} sx={{ gap: 0.75, flexShrink: 0 }}>
    <Button variant={i18n.language === 'en' ? 'contained' : 'outlined'} sx={buttonStyle(i18n.language === 'en')} onClick={() => void changeLanguage('en')}>{t('english')}</Button>
    <Button variant={i18n.language === 'te' ? 'contained' : 'outlined'} sx={buttonStyle(i18n.language === 'te')} onClick={() => void changeLanguage('te')}>{t('telugu')}</Button>
  </Stack>
}
