create table otp_challenges (
  id uuid primary key,
  mobile_number varchar(10) not null,
  client_type varchar(16) not null check (client_type in ('WEB','MOBILE')),
  otp_hash varchar(64) not null,
  provider_reference varchar(128),
  state varchar(16) not null check (state in ('PENDING','VERIFIED','LOCKED','REVOKED')),
  failed_attempts integer not null default 0,
  created_at timestamptz not null,
  expires_at timestamptz not null,
  last_sent_at timestamptz not null,
  verified_at timestamptz,
  version bigint not null default 0
);

create index otp_challenges_mobile_created_at_idx on otp_challenges (mobile_number, created_at);
create index otp_challenges_expires_at_idx on otp_challenges (expires_at);

create table auth_sessions (
  id uuid primary key,
  user_id uuid not null references users(id),
  client_type varchar(16) not null check (client_type in ('WEB','MOBILE')),
  credential_hash varchar(64) not null unique,
  csrf_hash varchar(64),
  created_at timestamptz not null,
  last_used_at timestamptz not null,
  idle_expires_at timestamptz not null,
  absolute_expires_at timestamptz not null,
  revoked_at timestamptz,
  check ((client_type='WEB' and csrf_hash is not null) or (client_type='MOBILE' and csrf_hash is null))
);

create index auth_sessions_user_id_idx on auth_sessions (user_id);
create index auth_sessions_idle_expires_at_idx on auth_sessions (idle_expires_at);
create index auth_sessions_absolute_expires_at_idx on auth_sessions (absolute_expires_at);
