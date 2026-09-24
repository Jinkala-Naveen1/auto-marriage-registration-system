create table document_extraction_results (
  id uuid primary key,
  application_id uuid not null references marriage_applications(id) on delete cascade,
  evidence_type varchar(32) not null check (evidence_type in (
    'BRIDE_IDENTITY', 'GROOM_IDENTITY', 'BRIDE_AGE_PROOF', 'GROOM_AGE_PROOF',
    'ADDRESS_PROOF', 'MARRIAGE_EVIDENCE')),
  legal_name varchar(200),
  date_of_birth date,
  identity_value varchar(100),
  address_line1 varchar(300),
  city varchar(120),
  state varchar(120),
  postal_code varchar(12),
  marriage_date date,
  venue varchar(300),
  place varchar(300),
  created_at timestamptz not null,
  unique (application_id, evidence_type)
);
