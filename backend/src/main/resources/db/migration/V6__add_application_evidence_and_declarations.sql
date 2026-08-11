create table application_documents (
  id uuid primary key,
  application_id uuid not null references marriage_applications(id) on delete cascade,
  evidence_type varchar(32) not null check (evidence_type in (
    'BRIDE_IDENTITY', 'GROOM_IDENTITY', 'BRIDE_AGE_PROOF', 'GROOM_AGE_PROOF',
    'ADDRESS_PROOF', 'MARRIAGE_EVIDENCE')),
  original_filename varchar(120) not null check (
    original_filename = btrim(original_filename)
    and original_filename ~ '^[A-Za-z0-9][A-Za-z0-9._() -]{0,119}$'
    and original_filename !~ '^[A-Za-z0-9_-]{32,}$'),
  document_reference varchar(128) not null unique check (
    document_reference ~ '^[A-Za-z0-9_-]{1,128}$'),
  status varchar(32) not null check (status in ('PROVIDED', 'ACCEPTED', 'CORRECTION_REQUIRED')),
  registrar_note varchar(1000),
  version bigint not null check (version > 0),
  created_at timestamptz not null,
  updated_at timestamptz not null,
  unique (application_id, evidence_type)
);

create index application_documents_application_id_idx on application_documents (application_id);
create index application_documents_status_idx on application_documents (status);

create table application_declarations (
  application_id uuid not null references marriage_applications(id) on delete cascade,
  declaration_type varchar(32) not null check (declaration_type in (
    'INFORMATION_ACCURATE', 'BOTH_PARTIES_CONSENT')),
  accepted_by uuid not null references users(id),
  accepted_at timestamptz not null,
  version bigint not null check (version > 0),
  primary key (application_id, declaration_type)
);
