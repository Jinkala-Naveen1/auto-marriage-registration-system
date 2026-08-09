create table operation_idempotency (
  actor_id uuid not null references users(id),
  operation varchar(64) not null,
  idempotency_key varchar(128) not null,
  request_fingerprint varchar(64) not null,
  application_id uuid not null references marriage_applications(id) on delete cascade,
  resulting_version bigint,
  state varchar(16) not null check (state in ('PENDING', 'COMPLETED')),
  response_json jsonb,
  created_at timestamptz not null,
  completed_at timestamptz,
  primary key (actor_id, operation, idempotency_key),
  check ((state = 'PENDING' and resulting_version is null and response_json is null and completed_at is null)
      or (state = 'COMPLETED' and resulting_version is not null and response_json is not null and completed_at is not null))
);
