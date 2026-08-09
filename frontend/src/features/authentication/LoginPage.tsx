import { useState } from 'react'
import { Alert, Button, Paper, Stack, TextField, Typography } from '@mui/material'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import type { Services } from '../../api/services'
import { loginSchema } from './loginSchema'

type LoginInput = { mobileNumber: string }

export function LoginPage({ services }: { services: Services }) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [failure, setFailure] = useState(false)
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<LoginInput>({ resolver: zodResolver(loginSchema), defaultValues: { mobileNumber: '' } })

  const submit = handleSubmit(async ({ mobileNumber }) => {
    setFailure(false)
    try {
      const challenge = await services.authentication.requestOtp({ mobileNumber })
      navigate('/verify-otp', { state: challenge })
    } catch {
      setFailure(true)
    }
  })

  return <Paper sx={{ p: { xs: 3, sm: 5 }, maxWidth: 520, mx: 'auto' }}>
    <Stack component="form" spacing={3} onSubmit={(event) => void submit(event)} noValidate>
      <Typography component="h1" variant="h2">{t('loginTitle')}</Typography>
      {failure && <Alert severity="error">{t('unknownError')}</Alert>}
      <TextField label={t('mobileLabel')} helperText={errors.mobileNumber ? t(errors.mobileNumber.message ?? 'validation.mobile') : t('mobileHelp')} error={Boolean(errors.mobileNumber)} slotProps={{ htmlInput: { inputMode: 'tel', autoComplete: 'tel' } }} {...register('mobileNumber')} />
      <Button type="submit" variant="contained" disabled={isSubmitting}>{t('sendOtp')}</Button>
    </Stack>
  </Paper>
}
