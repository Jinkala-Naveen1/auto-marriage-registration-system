create table ocr_extractions (
  id uuid primary key,
  application_id uuid not null references marriage_applications(id) on delete cascade,
  owner_id uuid not null references users(id),
  document_kind varchar(32) not null check (document_kind in (
    'BRIDE_IDENTITY', 'GROOM_IDENTITY', 'WITNESS_IDENTITY', 'WEDDING_CARD')),
  witness_id uuid,
  original_filename varchar(120) not null,
  document_reference varchar(128) not null unique check (document_reference ~ '^[A-Za-z0-9_-]{20,128}$'),
  raw_text text not null,
  fields_json jsonb not null,
  status varchar(16) not null check (status in ('COMPLETED', 'FAILED', 'CONFIRMED')),
  engine_version varchar(80) not null,
  parser_version varchar(40) not null,
  created_at timestamptz not null,
  confirmed_at timestamptz,
  confirmed_values_json jsonb,
  source_application_version bigint,
  resulting_application_version bigint,
  check ((document_kind = 'WITNESS_IDENTITY') = (witness_id is not null)),
  check ((status = 'CONFIRMED') = (confirmed_at is not null)),
  check (status <> 'CONFIRMED' or (
    confirmed_values_json is not null and source_application_version is not null
    and resulting_application_version is not null))
);

create index ocr_extractions_application_id_idx on ocr_extractions(application_id, created_at desc);
