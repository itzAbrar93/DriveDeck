-- PING core schema: tenants, branches, staff, queue, notifications, billing, audit.
-- All tenant-owned rows carry organization_id so Row Level Security can isolate tenants.

create extension if not exists pgcrypto with schema extensions;
create extension if not exists citext with schema extensions;

-- ---------------------------------------------------------------------------
-- Enumerations
-- ---------------------------------------------------------------------------
create type public.org_role as enum ('owner', 'manager', 'receptionist');
create type public.org_status as enum ('active', 'suspended');
create type public.queue_status as enum (
  'waiting', 'notified', 'acknowledged', 'arrived',
  'completed', 'postponed', 'no_show', 'cancelled'
);
create type public.session_source as enum ('staff', 'qr', 'link');
create type public.actor_type as enum ('staff', 'guest', 'system');
create type public.subscription_status as enum ('trialing', 'active', 'past_due', 'canceled', 'expired');
create type public.billing_interval as enum ('monthly', 'annual');
create type public.notification_channel as enum ('in_app', 'web_push', 'sms', 'whatsapp');
create type public.notification_status as enum ('queued', 'sent', 'delivered', 'failed', 'skipped');

-- ---------------------------------------------------------------------------
-- Platform (PING owner) tables
-- ---------------------------------------------------------------------------
create table public.platform_admins (
  user_id uuid primary key references auth.users (id) on delete cascade,
  created_at timestamptz not null default now()
);

create table public.platform_settings (
  key text primary key check (key ~ '^[a-z0-9_]{2,64}$'),
  value jsonb not null,
  updated_at timestamptz not null default now(),
  updated_by uuid references auth.users (id) on delete set null
);

create table public.subscription_plans (
  id uuid primary key default gen_random_uuid(),
  code text not null unique check (code ~ '^[a-z0-9_-]{2,40}$'),
  name_en text not null check (char_length(name_en) between 1 and 80),
  name_ar text not null check (char_length(name_ar) between 1 and 80),
  description_en text,
  description_ar text,
  -- Prices are configured by the super admin, stored in minor units (halalas for SAR).
  -- NULL means "not offered on this interval" / "contact sales".
  price_monthly_minor integer check (price_monthly_minor >= 0),
  price_annual_minor integer check (price_annual_minor >= 0),
  currency char(3) not null default 'SAR',
  trial_days integer not null default 14 check (trial_days between 0 and 365),
  max_branches integer not null default 1 check (max_branches >= 1),
  max_staff integer not null default 3 check (max_staff >= 1),
  -- Monthly cap on external (paid) notifications: SMS + WhatsApp. NULL = unlimited.
  monthly_notification_limit integer check (monthly_notification_limit >= 0),
  features jsonb not null default '{}'::jsonb,
  is_active boolean not null default true,
  is_public boolean not null default true,
  sort_order integer not null default 0,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- ---------------------------------------------------------------------------
-- Users
-- ---------------------------------------------------------------------------
create table public.profiles (
  id uuid primary key references auth.users (id) on delete cascade,
  email extensions.citext,
  full_name text check (char_length(full_name) <= 120),
  locale text not null default 'ar' check (locale in ('ar', 'en')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- ---------------------------------------------------------------------------
-- Tenants
-- ---------------------------------------------------------------------------
create table public.organizations (
  id uuid primary key default gen_random_uuid(),
  name text not null check (char_length(name) between 2 and 120),
  slug text not null unique check (slug ~ '^[a-z0-9](?:[a-z0-9-]{1,46}[a-z0-9])$'),
  logo_url text check (logo_url is null or logo_url ~ '^https?://'),
  brand_color text check (brand_color is null or brand_color ~ '^#[0-9a-fA-F]{6}$'),
  default_locale text not null default 'ar' check (default_locale in ('ar', 'en')),
  contact_email extensions.citext,
  contact_phone text check (contact_phone is null or contact_phone ~ '^\+?[0-9]{6,16}$'),
  status public.org_status not null default 'active',
  suspended_reason text,
  -- PDPL: customer personal data (name, phone) is purged after this many days.
  data_retention_days integer not null default 90 check (data_retention_days between 1 and 3650),
  created_by uuid references auth.users (id) on delete set null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table public.subscriptions (
  id uuid primary key default gen_random_uuid(),
  organization_id uuid not null unique references public.organizations (id) on delete cascade,
  plan_id uuid not null references public.subscription_plans (id),
  status public.subscription_status not null default 'trialing',
  billing_interval public.billing_interval not null default 'monthly',
  trial_ends_at timestamptz,
  current_period_start timestamptz,
  current_period_end timestamptz,
  grace_period_ends_at timestamptz,
  cancel_at_period_end boolean not null default false,
  payment_provider text not null default 'manual',
  provider_customer_ref text,
  provider_subscription_ref text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table public.billing_records (
  id uuid primary key default gen_random_uuid(),
  organization_id uuid not null references public.organizations (id) on delete cascade,
  subscription_id uuid references public.subscriptions (id) on delete set null,
  plan_id uuid references public.subscription_plans (id),
  amount_minor integer not null check (amount_minor >= 0),
  currency char(3) not null default 'SAR',
  status text not null default 'pending' check (status in ('pending', 'paid', 'failed', 'refunded', 'void')),
  description text,
  billing_interval public.billing_interval,
  period_start timestamptz,
  period_end timestamptz,
  payment_provider text not null default 'manual',
  provider_ref text,
  issued_at timestamptz not null default now(),
  paid_at timestamptz,
  created_by uuid references auth.users (id) on delete set null
);
create index billing_records_org_idx on public.billing_records (organization_id, issued_at desc);

create table public.organization_memberships (
  id uuid primary key default gen_random_uuid(),
  organization_id uuid not null references public.organizations (id) on delete cascade,
  user_id uuid not null references auth.users (id) on delete cascade,
  role public.org_role not null,
  is_active boolean not null default true,
  created_by uuid references auth.users (id) on delete set null,
  created_at timestamptz not null default now(),
  unique (organization_id, user_id)
);
create index org_memberships_user_idx on public.organization_memberships (user_id);

create table public.branches (
  id uuid primary key default gen_random_uuid(),
  organization_id uuid not null references public.organizations (id) on delete cascade,
  name text not null check (char_length(name) between 1 and 120),
  -- Unguessable public identifier used in QR codes and registration links.
  public_key text not null unique default encode(extensions.gen_random_bytes(9), 'hex'),
  address text check (char_length(address) <= 300),
  timezone text not null default 'Asia/Riyadh',
  is_active boolean not null default true,
  -- Live switch: staff can stop accepting new customers (e.g. kitchen closing).
  accepting_customers boolean not null default true,
  operating_hours jsonb not null default '{}'::jsonb,
  -- Queue settings
  ticket_prefix text not null default 'A' check (ticket_prefix ~ '^[A-Z]{0,3}$'),
  self_registration_enabled boolean not null default true,
  allow_anonymous boolean not null default true,
  require_phone boolean not null default false,
  ask_party_size boolean not null default true,
  max_party_size integer not null default 20 check (max_party_size between 1 and 500),
  max_queue_size integer not null default 300 check (max_queue_size between 1 and 5000),
  -- Estimated waiting time
  eta_mode text not null default 'rolling' check (eta_mode in ('fixed', 'rolling')),
  avg_service_minutes integer not null default 5 check (avg_service_minutes between 1 and 240),
  service_points integer not null default 1 check (service_points between 1 and 100),
  -- Notification behaviour
  alert_sound text not null default 'ping' check (alert_sound in ('ping', 'chime', 'pulse', 'bell')),
  response_timeout_seconds integer not null default 180 check (response_timeout_seconds between 30 and 3600),
  timeout_action text not null default 'none' check (timeout_action in ('none', 'postpone', 'no_show')),
  ping_cooldown_seconds integer not null default 15 check (ping_cooldown_seconds between 5 and 300),
  auto_sms_on_ping boolean not null default false,
  auto_whatsapp_on_ping boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index branches_org_idx on public.branches (organization_id);

create table public.branch_memberships (
  branch_id uuid not null references public.branches (id) on delete cascade,
  user_id uuid not null references auth.users (id) on delete cascade,
  organization_id uuid not null references public.organizations (id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (branch_id, user_id)
);
create index branch_memberships_user_idx on public.branch_memberships (user_id);

-- ---------------------------------------------------------------------------
-- Queue
-- ---------------------------------------------------------------------------
create table public.ticket_counters (
  branch_id uuid not null references public.branches (id) on delete cascade,
  service_date date not null,
  last_number integer not null default 0,
  primary key (branch_id, service_date)
);

create sequence public.queue_sort_seq;

create table public.queue_sessions (
  id uuid primary key default gen_random_uuid(),
  organization_id uuid not null references public.organizations (id) on delete cascade,
  branch_id uuid not null references public.branches (id) on delete cascade,
  service_date date not null,
  ticket_number integer not null check (ticket_number > 0),
  ticket_code text not null,
  customer_name text check (char_length(customer_name) <= 80),
  customer_phone text check (customer_phone is null or customer_phone ~ '^\+?[0-9]{6,16}$'),
  party_size integer check (party_size between 1 and 500),
  notes text check (char_length(notes) <= 300),
  source public.session_source not null,
  status public.queue_status not null default 'waiting',
  sort_key bigint not null default nextval('public.queue_sort_seq') * 1024,
  -- Guest access: the link token is nonce + HMAC(server secret, nonce). Only the nonce is stored,
  -- so a database leak alone cannot be turned into working links.
  guest_nonce text not null unique,
  token_expires_at timestamptz not null,
  token_revoked_at timestamptz,
  -- Optimistic concurrency: every mutation increments version; clients send the version they saw.
  version integer not null default 1,
  ping_count integer not null default 0,
  last_pinged_at timestamptz,
  last_pinged_by uuid references auth.users (id) on delete set null,
  customer_response text check (customer_response in ('coming', 'more_time')),
  responded_at timestamptz,
  consent_at timestamptz,
  created_by uuid references auth.users (id) on delete set null,
  created_at timestamptz not null default now(),
  notified_at timestamptz,
  acknowledged_at timestamptz,
  arrived_at timestamptz,
  completed_at timestamptz,
  postponed_at timestamptz,
  no_show_at timestamptz,
  cancelled_at timestamptz,
  updated_at timestamptz not null default now(),
  pii_purged_at timestamptz,
  unique (branch_id, service_date, ticket_number)
);
create index queue_sessions_active_idx on public.queue_sessions (branch_id, service_date, status, sort_key);
create index queue_sessions_org_created_idx on public.queue_sessions (organization_id, created_at desc);
create index queue_sessions_branch_created_idx on public.queue_sessions (branch_id, created_at desc);
create index queue_sessions_phone_idx on public.queue_sessions (branch_id, customer_phone)
  where customer_phone is not null and status in ('waiting', 'notified', 'acknowledged', 'postponed');
create index queue_sessions_purge_idx on public.queue_sessions (created_at) where pii_purged_at is null;

create table public.queue_events (
  id bigint generated always as identity primary key,
  organization_id uuid not null references public.organizations (id) on delete cascade,
  branch_id uuid not null references public.branches (id) on delete cascade,
  session_id uuid not null references public.queue_sessions (id) on delete cascade,
  event_type text not null,
  from_status public.queue_status,
  to_status public.queue_status,
  actor_type public.actor_type not null,
  actor_user_id uuid references auth.users (id) on delete set null,
  data jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);
create index queue_events_session_idx on public.queue_events (session_id, created_at);
create index queue_events_branch_idx on public.queue_events (branch_id, created_at desc);

-- ---------------------------------------------------------------------------
-- Notifications
-- ---------------------------------------------------------------------------
create table public.notification_templates (
  id uuid primary key default gen_random_uuid(),
  organization_id uuid not null references public.organizations (id) on delete cascade,
  template_key text not null check (template_key in ('waiting_link', 'ping')),
  locale text not null check (locale in ('ar', 'en')),
  body text not null check (char_length(body) between 1 and 600),
  updated_at timestamptz not null default now(),
  unique (organization_id, template_key, locale)
);

create table public.notifications (
  id uuid primary key default gen_random_uuid(),
  organization_id uuid not null references public.organizations (id) on delete cascade,
  branch_id uuid not null references public.branches (id) on delete cascade,
  session_id uuid not null references public.queue_sessions (id) on delete cascade,
  channel public.notification_channel not null,
  template_key text,
  status public.notification_status not null default 'queued',
  provider text,
  provider_message_id text,
  error text,
  created_by uuid references auth.users (id) on delete set null,
  created_at timestamptz not null default now(),
  sent_at timestamptz
);
create index notifications_session_idx on public.notifications (session_id, created_at);
create index notifications_org_month_idx on public.notifications (organization_id, channel, created_at);

create table public.push_subscriptions (
  id uuid primary key default gen_random_uuid(),
  session_id uuid not null references public.queue_sessions (id) on delete cascade,
  endpoint text not null check (endpoint ~ '^https://'),
  p256dh text not null,
  auth text not null,
  created_at timestamptz not null default now(),
  unique (session_id, endpoint)
);

-- ---------------------------------------------------------------------------
-- Audit, errors, rate limiting
-- ---------------------------------------------------------------------------
create table public.audit_logs (
  id bigint generated always as identity primary key,
  organization_id uuid references public.organizations (id) on delete set null,
  actor_user_id uuid references auth.users (id) on delete set null,
  action text not null,
  target_type text,
  target_id text,
  data jsonb not null default '{}'::jsonb,
  ip inet,
  created_at timestamptz not null default now()
);
create index audit_logs_org_idx on public.audit_logs (organization_id, created_at desc);
create index audit_logs_created_idx on public.audit_logs (created_at desc);

create table public.error_logs (
  id bigint generated always as identity primary key,
  level text not null default 'error' check (level in ('warn', 'error', 'fatal')),
  source text not null,
  message text not null,
  context jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);
create index error_logs_created_idx on public.error_logs (created_at desc);

create table public.rate_limits (
  bucket text not null,
  window_start timestamptz not null,
  hits integer not null default 0,
  primary key (bucket, window_start)
);

-- ---------------------------------------------------------------------------
-- updated_at maintenance
-- ---------------------------------------------------------------------------
create or replace function public.touch_updated_at() returns trigger
language plpgsql set search_path = '' as $$
begin
  new.updated_at := now();
  return new;
end $$;

create trigger trg_touch before update on public.organizations for each row execute function public.touch_updated_at();
create trigger trg_touch before update on public.branches for each row execute function public.touch_updated_at();
create trigger trg_touch before update on public.subscriptions for each row execute function public.touch_updated_at();
create trigger trg_touch before update on public.subscription_plans for each row execute function public.touch_updated_at();
create trigger trg_touch before update on public.profiles for each row execute function public.touch_updated_at();
create trigger trg_touch before update on public.queue_sessions for each row execute function public.touch_updated_at();
create trigger trg_touch before update on public.notification_templates for each row execute function public.touch_updated_at();

-- Profiles are created automatically for every auth user.
create or replace function public.handle_new_user() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  insert into public.profiles (id, email, full_name, locale)
  values (
    new.id,
    new.email,
    nullif(left(coalesce(new.raw_user_meta_data ->> 'full_name', ''), 120), ''),
    case when new.raw_user_meta_data ->> 'locale' = 'en' then 'en' else 'ar' end
  )
  on conflict (id) do nothing;
  return new;
end $$;

create trigger on_auth_user_created after insert on auth.users
for each row execute function public.handle_new_user();
