import { useState } from 'react'
import { Alert, Button, Paper, Stack, TextField, Typography } from '@mui/material'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import type { Services } from '../../api/services'
import { otpSchema } from './otpSchema'
import { normalizeServiceError, type FrontendServiceError } from '../../api/normalizeServiceError'

type OtpInput = { otp: string }
type ChallengeState = { challengeRef: string; maskedDestination: string }

export function VerifyOtpPage({ services, onAuthenticated }: { services: Services; onAuthenticated: () => void }) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const location = useLocation()
  const challenge = location.state as ChallengeState | null
  const [failure, setFailure] = useState<FrontendServiceError>()
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<OtpInput>({ resolver: zodResolver(otpSchema), defaultValues: { otp: '' } })

  if (!challenge?.challengeRef) return <Navigate to="/login" replace />
  const submit = handleSubmit(async ({ otp }) => {
    setFailure(undefined)
    try {
      await services.authentication.verifyOtp({ challengeRef: challenge.challengeRef, otp })
      onAuthenticated()
      navigate('/citizen/dashboard', { replace: true })
    } catch (error) {
      const normalized = normalizeServiceError(error as Parameters<typeof normalizeServiceError>[0])
      if (normalized.reason === 'otp-expired' || normalized.reason === 'otp-attempts-exceeded') {
        navigate('/login', { replace: true, state: { challengeFailure: normalized.reason } })
        return
      }
      setFailure(normalized)
    }
  })

  return <Paper sx={{ p: { xs: 3, sm: 5 }, maxWidth: 520, mx: 'auto' }}>
    <Stack component="form" spacing={3} onSubmit={(event) => void submit(event)} noValidate>
      <Typography component="h1" variant="h2">{t('otpTitle')}</Typography>
      <Typography color="text.secondary">{challenge.maskedDestination}</Typography>
      {failure && <Alert severity="error">{t(failure.kind === 'network' ? 'networkError' : failure.kind === 'rate-limited' ? 'rateLimited' : 'invalidOtp')}</Alert>}
      <TextField label={t('otpLabel')} helperText={errors.otp ? t(errors.otp.message ?? 'validation.otp') : t('otpHelp')} error={Boolean(errors.otp)} slotProps={{ htmlInput: { inputMode: 'numeric', autoComplete: 'one-time-code', maxLength: 6 } }} {...register('otp')} />
      <Button type="submit" variant="contained" disabled={isSubmitting}>{t('verify')}</Button>
    </Stack>
  </Paper>
}
