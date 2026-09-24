create table application_submission_snapshots (
  id uuid primary key,
  application_id uuid not null references marriage_applications(id) on delete cascade,
  submission_number int not null check (submission_number > 0),
  application_version bigint not null check (application_version > 0),
  schema_version int not null check (schema_version > 0),
  draft jsonb not null,
  submitted_at timestamptz not null,
  submitted_by uuid not null references users(id),
  unique (application_id, submission_number),
  unique (application_id, application_version)
);

create index application_submission_snapshots_application_id_idx
  on application_submission_snapshots (application_id);

create table application_submission_declarations (
  snapshot_id uuid not null references application_submission_snapshots(id) on delete cascade,
  declaration_type varchar(32) not null check (declaration_type in (
    'INFORMATION_ACCURATE', 'BOTH_PARTIES_CONSENT')),
  primary key (snapshot_id, declaration_type)
);

create table application_submission_documents (
  id uuid primary key,
  snapshot_id uuid not null references application_submission_snapshots(id) on delete cascade,
  evidence_type varchar(32) not null check (evidence_type in (
    'BRIDE_IDENTITY', 'GROOM_IDENTITY', 'BRIDE_AGE_PROOF', 'GROOM_AGE_PROOF',
    'ADDRESS_PROOF', 'MARRIAGE_EVIDENCE')),
  original_filename varchar(120) not null,
  detected_media_type varchar(32),
  size_bytes bigint check (size_bytes is null or size_bytes > 0),
  sha256 char(64),
  storage_reference varchar(512) not null,
  status varchar(32) not null check (status in ('PROVIDED', 'ACCEPTED', 'CORRECTION_REQUIRED')),
  registrar_note varchar(1000),
  document_version bigint not null check (document_version > 0),
  unique (snapshot_id, evidence_type)
);

create index application_submission_documents_snapshot_id_idx
  on application_submission_documents (snapshot_id);
