create extension if not exists pgcrypto;

create table if not exists public.bgs_devices (
  id uuid primary key default gen_random_uuid(),
  device_name text not null default 'BGS Command Core Android',
  device_token_hash text not null unique,
  status text not null default 'pending' check (status in ('pending','online','offline','revoked')),
  last_seen_at timestamptz,
  app_version text,
  created_at timestamptz not null default now()
);

create table if not exists public.bgs_pairing_codes (
  code_hash text primary key,
  expires_at timestamptz not null,
  consumed_at timestamptz
);

create table if not exists public.bgs_commands (
  id uuid primary key default gen_random_uuid(),
  device_id uuid references public.bgs_devices(id) on delete cascade,
  command text not null check (command in ('refresh_integrations','collect_diagnostics','start_github_build','sync_workspace')),
  payload jsonb not null default '{}'::jsonb,
  status text not null default 'queued' check (status in ('queued','claimed','succeeded','failed','expired')),
  result jsonb,
  created_at timestamptz not null default now(),
  claimed_at timestamptz,
  completed_at timestamptz
);

create index if not exists bgs_commands_device_status_idx on public.bgs_commands(device_id,status,created_at);
alter table public.bgs_devices enable row level security;
alter table public.bgs_pairing_codes enable row level security;
alter table public.bgs_commands enable row level security;
revoke all on public.bgs_devices, public.bgs_pairing_codes, public.bgs_commands from anon, authenticated;

create or replace function public.bgs_claim_commands(p_device_id uuid, p_limit int default 5)
returns setof public.bgs_commands language sql security definer set search_path = public
as $$
  update public.bgs_commands
  set status='claimed', claimed_at=now()
  where id in (
    select id from public.bgs_commands
    where device_id=p_device_id and status='queued'
    order by created_at
    limit greatest(1, least(p_limit, 10))
    for update skip locked
  )
  returning *;
$$;
revoke all on function public.bgs_claim_commands(uuid,int) from public, anon, authenticated;
