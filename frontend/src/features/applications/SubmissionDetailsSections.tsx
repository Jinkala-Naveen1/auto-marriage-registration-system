import { Chip, Paper, Stack, Typography } from '@mui/material'
import { useTranslation } from 'react-i18next'
import type { CitizenDraft, DeclarationType, SubmissionVersionSummary } from '../../api/applicationModels'

type TFunction = ReturnType<typeof useTranslation>['t']

export function formatOrFallback(value: string | null | undefined, t: TFunction): string {
  return value && value.trim() !== '' ? value : t('notProvided')
}

function formatDate(value: string | undefined, t: TFunction): string {
  if (!value) return t('notProvided')
  const parsed = new Date(value)
  if (Number.isNaN(parsed.getTime())) return t('notProvided')
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(parsed)
}

function Field({ label, value }: { label: string; value: string }) {
  return <div><Typography component="dt" variant="body2" color="text.secondary">{label}</Typography>
    <Typography component="dd" sx={{ m: 0, mb: 1.5 }}>{value}</Typography></div>
}

function SectionCard({ heading, children }: { heading: string; children: React.ReactNode }) {
  return <Paper component="section" variant="outlined" sx={{ p: { xs: 2, sm: 3 } }} aria-labelledby={`${heading}-heading`}>
    <Typography component="h2" variant="h5" sx={{ mb: 2 }} id={`${heading}-heading`}>{heading}</Typography>
    <Stack component="dl" sx={{ m: 0 }}>{children}</Stack>
  </Paper>
}

export function SubmissionSummarySection({ application }: { application: CitizenDraft['application'] }) {
  const { t } = useTranslation()
  return <SectionCard heading={t('applicationMetadataHeading')}>
    <Field label={t('applicationTypeLabel')} value={formatOrFallback(application?.applicationType, t)} />
    <Field label={t('jurisdictionLabel')} value={formatOrFallback(application?.jurisdiction, t)} />
    <Field label={t('registrationOfficeLabel')} value={formatOrFallback(application?.registrationOffice, t)} />
  </SectionCard>
}

export function SubmissionPartySection({ party, value }: { party: 'bride' | 'groom'; value: CitizenDraft['bride'] }) {
  const { t } = useTranslation()
  const partyLabel = t(party)
  return <SectionCard heading={party === 'bride' ? t('brideDetailsHeading') : t('groomDetailsHeading')}>
    <Field label={t('legalName', { party: partyLabel })} value={formatOrFallback(value?.legalName, t)} />
    <Field label={t('dateOfBirth', { party: partyLabel })} value={formatDate(value?.dateOfBirth, t)} />
    <Field label={t('mobileNumber', { party: partyLabel })} value={formatOrFallback(value?.mobileNumber, t)} />
    <Field label={t('identityType', { party: partyLabel })} value={formatOrFallback(value?.identity?.type, t)} />
    <Field label={t('identityValue', { party: partyLabel })} value={formatOrFallback(value?.identity?.value, t)} />
    <Field label={t('addressLine1', { party: partyLabel })} value={formatOrFallback(value?.address?.line1, t)} />
    <Field label={t('addressLine2', { party: partyLabel })} value={formatOrFallback(value?.address?.line2, t)} />
    <Field label={t('city', { party: partyLabel })} value={formatOrFallback(value?.address?.city, t)} />
    <Field label={t('state', { party: partyLabel })} value={formatOrFallback(value?.address?.state, t)} />
    <Field label={t('postalCode', { party: partyLabel })} value={formatOrFallback(value?.address?.postalCode, t)} />
  </SectionCard>
}

export function SubmissionMarriageSection({ marriage }: { marriage: CitizenDraft['marriage'] }) {
  const { t } = useTranslation()
  return <SectionCard heading={t('marriageDetailsHeading')}>
    <Field label={t('marriageDate')} value={formatDate(marriage?.marriageDate, t)} />
    <Field label={t('marriagePlace')} value={formatOrFallback(marriage?.place, t)} />
    <Field label={t('marriageVenue')} value={formatOrFallback(marriage?.venue, t)} />
    <Field label={t('marriageCategory')} value={formatOrFallback(marriage?.category, t)} />
    <Field label={t('marriageJurisdiction')} value={formatOrFallback(marriage?.jurisdiction, t)} />
  </SectionCard>
}

export function SubmissionWitnessesSection({ witnesses }: { witnesses: CitizenDraft['witnesses'] }) {
  const { t } = useTranslation()
  const items = witnesses ?? []
  return <Paper component="section" variant="outlined" sx={{ p: { xs: 2, sm: 3 } }}>
    <Typography component="h2" variant="h5" sx={{ mb: 2 }}>{t('witnessesHeading')}</Typography>
    <Stack spacing={2}>
      {items.length === 0 && <Typography color="text.secondary">{t('notProvided')}</Typography>}
      {items.map((witness, index) => <div key={witness.id ?? index}>
        <Typography component="h3" variant="subtitle1" sx={{ mb: 1 }}>{t('witness', { number: index + 1 })}</Typography>
        <Stack component="dl" sx={{ m: 0 }}>
          <Field label={t('legalName', { party: t('witness', { number: index + 1 }) })} value={formatOrFallback(witness.legalName, t)} />
          <Field label={t('mobileNumber', { party: t('witness', { number: index + 1 }) })} value={formatOrFallback(witness.mobileNumber, t)} />
          <Field label={t('identityType', { party: t('witness', { number: index + 1 }) })} value={formatOrFallback(witness.identity?.type, t)} />
          <Field label={t('identityValue', { party: t('witness', { number: index + 1 }) })} value={formatOrFallback(witness.identity?.value, t)} />
        </Stack>
      </div>)}
    </Stack>
  </Paper>
}

const DECLARATION_KEYS: Record<DeclarationType, string> = {
  INFORMATION_ACCURATE: 'accurateDeclaration',
  BOTH_PARTIES_CONSENT: 'consentDeclaration',
}

export function SubmissionDeclarationsSection({ accepted }: { accepted: DeclarationType[] }) {
  const { t } = useTranslation()
  return <Paper component="section" variant="outlined" sx={{ p: { xs: 2, sm: 3 } }}>
    <Typography component="h2" variant="h5" sx={{ mb: 2 }}>{t('declarationsHeading')}</Typography>
    <Stack component="ul" spacing={1} sx={{ listStyle: 'none', p: 0, m: 0 }}>
      {accepted.map((type) => <Typography component="li" key={type}>{t(DECLARATION_KEYS[type])}</Typography>)}
      {accepted.length === 0 && <Typography color="text.secondary">{t('notProvided')}</Typography>}
    </Stack>
  </Paper>
}

export function SubmissionVersionSelector({ versions, selected, onChange }: {
  versions: SubmissionVersionSummary[]
  selected: number
  onChange: (submissionNumber: number) => void
}) {
  const { t } = useTranslation()
  if (versions.length <= 1) return null
  return <Stack component="section" spacing={1}>
    <Typography component="h2" variant="h6" id="submission-version-label">{t('submissionVersionLabel')}</Typography>
    <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap' }} role="group" aria-labelledby="submission-version-label">
      {versions.map((version, index) => <Chip
        key={version.submissionNumber}
        color={version.submissionNumber === selected ? 'primary' : 'default'}
        variant={version.submissionNumber === selected ? 'filled' : 'outlined'}
        onClick={() => onChange(version.submissionNumber)}
        label={`${t('submissionVersionOption', { number: version.submissionNumber, date: formatDate(version.submittedAt, t) })}${index === 0 ? ` (${t('latestSubmissionBadge')})` : ''}`}
      />)}
    </Stack>
  </Stack>
}
