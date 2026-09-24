import { Alert, Stack, TextField } from '@mui/material'
import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import type { components } from '../../api/generated/schema'
import type { ApplicationService, ExtractedFields } from '../../api/applicationModels'
import { partySchema } from './applicationSchemas'
import { StepActions } from './StepActions'
import { DocumentExtractionUploader } from './DocumentExtractionUploader'
import { useTranslation } from 'react-i18next'

type Values = z.infer<typeof partySchema>

export function PartyDetailsStep({ party, value, onSave, onPrevious, applications, applicationId }: {
  party: 'bride' | 'groom'
  value: components['schemas']['PartyDraft']
  onSave: (value: Values) => Promise<void>
  onPrevious: () => void
  applications: ApplicationService
  applicationId: string
}) {
  const { t } = useTranslation()
  const prefix = t(party)
  const [failed, setFailed] = useState(false)
  const { register, handleSubmit, setValue, getValues, formState: { errors, isSubmitting } } = useForm<Values>({
    resolver: zodResolver(partySchema),
    defaultValues: {
      legalName: value.legalName ?? '', dateOfBirth: value.dateOfBirth ?? '', mobileNumber: value.mobileNumber ?? '',
      identity: { type: value.identity?.type ?? '', value: value.identity?.value ?? '' },
      address: { line1: value.address?.line1 ?? '', line2: value.address?.line2 ?? '', city: value.address?.city ?? '', state: value.address?.state ?? '', postalCode: value.address?.postalCode ?? '' },
    },
  })
  const submit = handleSubmit(async (values) => { setFailed(false); try { await onSave(values) } catch { setFailed(true) } })
  const message = (error: unknown) => error ? t('invalidField') : undefined
  const applyExtractedFields = (fields: ExtractedFields) => {
    if (fields.legalName && !getValues('legalName')) setValue('legalName', fields.legalName)
    if (fields.dateOfBirth && !getValues('dateOfBirth')) setValue('dateOfBirth', fields.dateOfBirth)
    if (fields.identityValue && !getValues('identity.value')) setValue('identity.value', fields.identityValue)
    if (fields.identityValue && !getValues('identity.type')) setValue('identity.type', 'AADHAAR')
    if (fields.addressLine1 && !getValues('address.line1')) setValue('address.line1', fields.addressLine1)
    if (fields.city && !getValues('address.city')) setValue('address.city', fields.city)
    if (fields.state && !getValues('address.state')) setValue('address.state', fields.state)
    if (fields.postalCode && !getValues('address.postalCode')) setValue('address.postalCode', fields.postalCode)
  }
  return <Stack component="form" spacing={3} noValidate onSubmit={(event) => void submit(event)}>
    {failed && <Alert severity="error">{t('saveError')}</Alert>}
    <DocumentExtractionUploader applications={applications} applicationId={applicationId}
      evidenceType={party === 'bride' ? 'BRIDE_IDENTITY' : 'GROOM_IDENTITY'} label={t('identityDocument', { party: prefix })}
      onApply={applyExtractedFields}
      fields={[
        { key: 'legalName', label: t('legalName', { party: prefix }) },
        { key: 'dateOfBirth', label: t('dateOfBirth', { party: prefix }) },
        { key: 'identityValue', label: t('identityValue', { party: prefix }) },
        { key: 'addressLine1', label: t('addressLine1', { party: prefix }) },
        { key: 'city', label: t('city', { party: prefix }) },
        { key: 'state', label: t('state', { party: prefix }) },
        { key: 'postalCode', label: t('postalCode', { party: prefix }) },
      ]} />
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
