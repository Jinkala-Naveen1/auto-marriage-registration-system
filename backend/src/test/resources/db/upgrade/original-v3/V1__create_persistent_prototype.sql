create table users (
  id uuid primary key,
  mobile_number varchar(10) not null unique,
  role varchar(32) not null check (role in ('CITIZEN', 'REGISTRAR')),
  created_at timestamptz not null default now()
);

create sequence application_number_seq start with 1001;

create table marriage_applications (
  id uuid primary key,
  application_number varchar(32) not null unique,
  owner_id uuid not null references users(id),
  status varchar(32) not null,
  payload jsonb not null,
  version bigint not null default 0,
  created_at timestamptz not null,
  updated_at timestamptz not null
);

create table application_history (
  id bigserial primary key,
  application_id uuid not null references marriage_applications(id) on delete cascade,
  from_status varchar(32),
  to_status varchar(32) not null,
  comment text not null,
  actor_id uuid not null references users(id),
  actor_role varchar(32) not null,
  occurred_at timestamptz not null
);

create table certificates (
  id uuid primary key,
  application_id uuid not null unique references marriage_applications(id),
  certificate_number varchar(64) not null unique,
  verification_code varchar(32) not null unique,
  generated_at timestamptz not null,
  draft boolean not null
);
