alter table otp_challenges
  add column request_source_key varchar(128) not null default 'legacy';

create index otp_challenges_source_created_at_idx
  on otp_challenges (request_source_key, created_at);
