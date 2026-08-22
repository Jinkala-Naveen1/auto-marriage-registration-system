import { Button, Divider, Stack, TextField, Typography } from '@mui/material'
import { zodResolver } from '@hookform/resolvers/zod'
import { useFieldArray, useForm } from 'react-hook-form'
import { z } from 'zod'
import type { components } from '../../api/generated/schema'
import { witnessesSchema } from './applicationSchemas'
import { StepActions } from './StepActions'
import { useTranslation } from 'react-i18next'

type Witness = z.infer<typeof witnessesSchema>[number]
const formSchema = z.object({ witnesses: witnessesSchema })

function newWitness(): Witness {
  return { id: crypto.randomUUID(), legalName: '', mobileNumber: '', identity: { type: '', value: '' }, address: {} }
}

export function WitnessesStep({ value, onSave, onPrevious }: {
  value: components['schemas']['WitnessDraft'][]
  onSave: (value: Witness[]) => Promise<void>
  onPrevious: () => void
}) {
  const { t } = useTranslation()
  const { control, register, handleSubmit, formState: { errors, isSubmitting } } = useForm<{ witnesses: Witness[] }>({
    resolver: zodResolver(formSchema), defaultValues: { witnesses: value.map((item) => ({
      id: item.id!, legalName: item.legalName ?? '', mobileNumber: item.mobileNumber ?? '',
      identity: { type: item.identity?.type ?? '', value: item.identity?.value ?? '' },
      address: { line1: item.address?.line1 ?? '', line2: item.address?.line2 ?? '', city: item.address?.city ?? '', state: item.address?.state ?? '', postalCode: item.address?.postalCode ?? '' },
    })) },
  })
  const { fields, append, remove } = useFieldArray({ control, name: 'witnesses' })
  return <Stack component="form" spacing={3} noValidate onSubmit={(event) => void handleSubmit(({ witnesses }) => onSave(witnesses))(event)}>
    <Typography>{t('witnessInstruction')}</Typography>
    {fields.map((field, index) => <Stack component="fieldset" spacing={2} key={field.id} sx={{ border: 0, p: 0, m: 0 }}>
      <Typography component="legend" variant="h6">{t('witness', { number: index + 1 })}</Typography>
      <input type="hidden" {...register(`witnesses.${index}.id`)} />
      <TextField label={t('legalName', { party: t('witness', { number: index + 1 }) })} error={Boolean(errors.witnesses?.[index]?.legalName)} helperText={errors.witnesses?.[index]?.legalName && t('requiredField')} {...register(`witnesses.${index}.legalName`)} />
      <TextField label={t('mobileNumber', { party: t('witness', { number: index + 1 }) })} slotProps={{ htmlInput: { inputMode: 'tel' } }} error={Boolean(errors.witnesses?.[index]?.mobileNumber)} helperText={errors.witnesses?.[index]?.mobileNumber && t('mobileInvalid')} {...register(`witnesses.${index}.mobileNumber`)} />
      <TextField label={t('identityType', { party: t('witness', { number: index + 1 }) })} {...register(`witnesses.${index}.identity.type`)} />
      <TextField label={t('identityValue', { party: t('witness', { number: index + 1 }) })} {...register(`witnesses.${index}.identity.value`)} />
      <TextField label={t('addressLine1', { party: t('witness', { number: index + 1 }) })} {...register(`witnesses.${index}.address.line1`)} />
      <TextField label={t('addressLine2', { party: t('witness', { number: index + 1 }) })} {...register(`witnesses.${index}.address.line2`)} />
      <TextField label={t('city', { party: t('witness', { number: index + 1 }) })} {...register(`witnesses.${index}.address.city`)} />
      <TextField label={t('state', { party: t('witness', { number: index + 1 }) })} {...register(`witnesses.${index}.address.state`)} />
      <TextField label={t('postalCode', { party: t('witness', { number: index + 1 }) })} {...register(`witnesses.${index}.address.postalCode`)} />
      {fields.length > 2 && index >= 2 && <Button type="button" color="error" onClick={() => remove(index)}>{t('removeWitness', { number: index + 1 })}</Button>}
      <Divider />
    </Stack>)}
    <Button type="button" onClick={() => append(newWitness())}>{t('addWitness')}</Button>
    <StepActions pending={isSubmitting} onPrevious={onPrevious} />
  </Stack>
}
