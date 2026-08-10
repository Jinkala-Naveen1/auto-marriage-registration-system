create index otp_challenges_expires_at_idx on otp_challenges (expires_at);
create index auth_sessions_idle_expires_at_idx on auth_sessions (idle_expires_at);
create index auth_sessions_absolute_expires_at_idx on auth_sessions (absolute_expires_at);
