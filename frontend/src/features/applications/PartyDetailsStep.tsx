import { Alert, Stack, TextField } from '@mui/material'
import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import type { components } from '../../api/generated/schema'
import { partySchema } from './applicationSchemas'
import { StepActions } from './StepActions'
import { useTranslation } from 'react-i18next'

type Values = z.infer<typeof partySchema>

export function PartyDetailsStep({ party, value, onSave, onPrevious }: {
  party: 'bride' | 'groom'
  value: components['schemas']['PartyDraft']
  onSave: (value: Values) => Promise<void>
  onPrevious: () => void
}) {
  const { t } = useTranslation()
  const prefix = t(party)
  const [failed, setFailed] = useState(false)
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<Values>({
    resolver: zodResolver(partySchema),
    defaultValues: {
      legalName: value.legalName ?? '', dateOfBirth: value.dateOfBirth ?? '', mobileNumber: value.mobileNumber ?? '',
      identity: { type: value.identity?.type ?? '', value: value.identity?.value ?? '' },
      address: { line1: value.address?.line1 ?? '', line2: value.address?.line2 ?? '', city: value.address?.city ?? '', state: value.address?.state ?? '', postalCode: value.address?.postalCode ?? '' },
    },
  })
  const submit = handleSubmit(async (values) => { setFailed(false); try { await onSave(values) } catch { setFailed(true) } })
  const message = (error: unknown) => error ? t('invalidField') : undefined
  return <Stack component="form" spacing={3} noValidate onSubmit={(event) => void submit(event)}>
    {failed && <Alert severity="error">{t('saveError')}</Alert>}
    <TextField label={t('legalName', { party: prefix })} error={Boolean(errors.legalName)} helperText={message(errors.legalName)} {...register('legalName')} />
    <TextField label={t('dateOfBirth', { party: prefix })} type="date" slotProps={{ inputLabel: { shrink: true } }} error={Boolean(errors.dateOfBirth)} helperText={message(errors.dateOfBirth)} {...register('dateOfBirth')} />
    <TextField label={t('mobileNumber', { party: prefix })} error={Boolean(errors.mobileNumber)} helperText={errors.mobileNumber ? t('mobileInvalid') : undefined} slotProps={{ htmlInput: { inputMode: 'tel' } }} {...register('mobileNumber')} />
    <TextField label={t('identityType', { party: prefix })} {...register('identity.type')} />
    <TextField label={t('identityValue', { party: prefix })} {...register('identity.value')} />
    <TextField label={t('addressLine1', { party: prefix })} {...register('address.line1')} />
    <TextField label={t('addressLine2', { party: prefix })} {...register('address.line2')} />
    <TextField label={t('city', { party: prefix })} {...register('address.city')} />
    <TextField label={t('state', { party: prefix })} {...register('address.state')} />
    <TextField label={t('postalCode', { party: prefix })} {...register('address.postalCode')} />
    <StepActions pending={isSubmitting} onPrevious={onPrevious} />
  </Stack>
}
