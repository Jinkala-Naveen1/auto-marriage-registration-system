import { Alert, Stack, TextField } from '@mui/material'
import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import type { components } from '../../api/generated/schema'
import { partySchema } from './applicationSchemas'
import { StepActions } from './StepActions'

type Values = z.infer<typeof partySchema>

export function PartyDetailsStep({ party, value, onSave, onPrevious }: {
  party: 'bride' | 'groom'
  value: components['schemas']['PartyDraft']
  onSave: (value: Values) => Promise<void>
  onPrevious: () => void
}) {
  const prefix = party === 'bride' ? 'Bride' : 'Groom'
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
  const message = (error: unknown) => error ? 'This field is required or invalid' : undefined
  return <Stack component="form" spacing={3} noValidate onSubmit={(event) => void submit(event)}>
    {failed && <Alert severity="error">Unable to save. Your entries are still here; try again.</Alert>}
    <TextField label={`${prefix} legal name`} error={Boolean(errors.legalName)} helperText={message(errors.legalName)} {...register('legalName')} />
    <TextField label={`${prefix} date of birth`} type="date" slotProps={{ inputLabel: { shrink: true } }} error={Boolean(errors.dateOfBirth)} helperText={message(errors.dateOfBirth)} {...register('dateOfBirth')} />
    <TextField label={`${prefix} mobile number`} error={Boolean(errors.mobileNumber)} helperText={errors.mobileNumber ? 'Mobile number must contain 10 digits' : undefined} slotProps={{ htmlInput: { inputMode: 'tel' } }} {...register('mobileNumber')} />
    <TextField label={`${prefix} identity type`} {...register('identity.type')} />
    <TextField label={`${prefix} identity value`} {...register('identity.value')} />
    <TextField label={`${prefix} address line 1`} {...register('address.line1')} />
    <TextField label={`${prefix} address line 2`} {...register('address.line2')} />
    <TextField label={`${prefix} city`} {...register('address.city')} />
    <TextField label={`${prefix} state`} {...register('address.state')} />
    <TextField label={`${prefix} postal code`} {...register('address.postalCode')} />
    <StepActions pending={isSubmitting} onPrevious={onPrevious} />
  </Stack>
}
