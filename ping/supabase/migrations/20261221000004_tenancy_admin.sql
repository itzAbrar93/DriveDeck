-- Tenant onboarding, branches, staff, analytics, platform administration, realtime and jobs.

-- ---------------------------------------------------------------------------
-- Onboarding
-- ---------------------------------------------------------------------------
create or replace function private.start_subscription(p_org uuid, p_plan_code text) returns void
language plpgsql security definer set search_path = '' as $$
declare p public.subscription_plans;
begin
  select * into p from public.subscription_plans
  where code = coalesce(p_plan_code, private.setting('default_plan_code', '"trial"'::jsonb) #>> '{}') and is_active;
  if not found then
    select * into p from public.subscription_plans where is_active order by sort_order limit 1;
  end if;
  if not found then raise exception 'no_plan_configured'; end if;
  insert into public.subscriptions (organization_id, plan_id, status, trial_ends_at, current_period_start)
  values (p_org, p.id, 'trialing', now() + make_interval(days => p.trial_days), now());
end $$;

create or replace function public.create_organization(p_name text, p_slug text, p_branch_name text, p_locale text)
returns uuid
language plpgsql security definer set search_path = '' as $$
declare
  v_org uuid;
  v_branch uuid;
begin
  if auth.uid() is null then raise exception 'forbidden'; end if;
  if not (private.setting('self_signup_enabled', 'true'::jsonb))::text::boolean and not private.is_platform_admin() then
    raise exception 'signup_disabled';
  end if;
  if exists (select 1 from public.organization_memberships where user_id = auth.uid() and role = 'owner')
     and not private.is_platform_admin() then
    raise exception 'already_has_organization';
  end if;
  if exists (select 1 from public.organizations where slug = lower(p_slug)) then raise exception 'slug_taken'; end if;

  insert into public.organizations (name, slug, default_locale, created_by, contact_email)
  values (btrim(p_name), lower(p_slug), case when p_locale = 'en' then 'en' else 'ar' end, auth.uid(),
          (select email from auth.users where id = auth.uid()))
  returning id into v_org;
  insert into public.organization_memberships (organization_id, user_id, role, created_by)
  values (v_org, auth.uid(), 'owner', auth.uid());
  insert into public.branches (organization_id, name) values (v_org, coalesce(nullif(btrim(p_branch_name), ''), btrim(p_name)))
  returning id into v_branch;
  perform private.start_subscription(v_org, null);
  perform private.audit(v_org, 'organization.create', 'organization', v_org::text, jsonb_build_object('slug', lower(p_slug)));
  return v_org;
end $$;

-- ---------------------------------------------------------------------------
-- Branches
-- ---------------------------------------------------------------------------
create or replace function public.create_branch(p_org uuid, p_name text) returns uuid
language plpgsql security definer set search_path = '' as $$
declare
  v_id uuid;
  v_count int;
  v_max int;
begin
  if not private.is_org_owner(p_org) then raise exception 'forbidden'; end if;
  perform private.assert_operational(p_org);
  perform pg_advisory_xact_lock(hashtextextended('ping.org:' || p_org::text, 0));
  select count(*) into v_count from public.branches where organization_id = p_org and is_active;
  v_max := (private.plan_for(p_org)).max_branches;
  if v_max is not null and v_count >= v_max then raise exception 'plan_limit_branches'; end if;
  insert into public.branches (organization_id, name) values (p_org, btrim(p_name)) returning id into v_id;
  perform private.audit(p_org, 'branch.create', 'branch', v_id::text, jsonb_build_object('name', p_name));
  return v_id;
end $$;

-- Generates a new public key: old QR codes and registration links stop working.
create or replace function public.rotate_branch_key(p_branch uuid) returns text
language plpgsql security definer set search_path = '' as $$
declare v_key text := encode(extensions.gen_random_bytes(9), 'hex');
begin
  if not private.can_manage_branch(p_branch) then raise exception 'forbidden'; end if;
  update public.branches set public_key = v_key where id = p_branch;
  return v_key;
end $$;

-- Reactivating a branch counts against the plan limit.
create or replace function private.check_branch_reactivation() returns trigger
language plpgsql security definer set search_path = '' as $$
declare v_max int;
begin
  if new.is_active and not old.is_active then
    v_max := (private.plan_for(new.organization_id)).max_branches;
    if (select count(*) from public.branches where organization_id = new.organization_id and is_active) >= v_max then
      raise exception 'plan_limit_branches';
    end if;
  end if;
  return new;
end $$;
create trigger trg_branch_reactivation before update of is_active on public.branches
for each row execute function private.check_branch_reactivation();

-- ---------------------------------------------------------------------------
-- Staff
-- ---------------------------------------------------------------------------
-- Called by the server after it created (or found) the auth user with the admin API.
create or replace function public.upsert_staff_member(
  p_org uuid, p_user uuid, p_role public.org_role, p_branch_ids uuid[], p_active boolean
) returns void
language plpgsql security definer set search_path = '' as $$
declare
  v_existing public.organization_memberships;
  v_count int;
  v_max int;
begin
  if not private.is_org_owner(p_org) then raise exception 'forbidden'; end if;
  if p_role = 'owner' then raise exception 'cannot_assign_owner'; end if;
  if p_user = auth.uid() then raise exception 'cannot_change_self'; end if;
  perform pg_advisory_xact_lock(hashtextextended('ping.org:' || p_org::text, 0));

  select * into v_existing from public.organization_memberships where organization_id = p_org and user_id = p_user;
  if found and v_existing.role = 'owner' then raise exception 'cannot_change_owner'; end if;

  if coalesce(p_active, true) and (not found or not v_existing.is_active) then
    perform private.assert_operational(p_org);
    select count(*) into v_count from public.organization_memberships where organization_id = p_org and is_active;
    v_max := (private.plan_for(p_org)).max_staff;
    if v_max is not null and v_count >= v_max then raise exception 'plan_limit_staff'; end if;
  end if;

  if exists (select 1 from unnest(coalesce(p_branch_ids, '{}')) bid
             where not exists (select 1 from public.branches where id = bid and organization_id = p_org)) then
    raise exception 'invalid_branch';
  end if;

  insert into public.organization_memberships (organization_id, user_id, role, is_active, created_by)
  values (p_org, p_user, p_role, coalesce(p_active, true), auth.uid())
  on conflict (organization_id, user_id) do update set role = excluded.role, is_active = excluded.is_active;

  delete from public.branch_memberships where organization_id = p_org and user_id = p_user;
  if coalesce(p_active, true) then
    insert into public.branch_memberships (branch_id, user_id, organization_id)
    select distinct bid, p_user, p_org from unnest(coalesce(p_branch_ids, '{}')) bid;
  end if;

  perform private.audit(p_org, case when v_existing.id is null then 'staff.add' else 'staff.update' end, 'user', p_user::text,
    jsonb_build_object('role', p_role, 'branches', p_branch_ids, 'active', coalesce(p_active, true)));
end $$;

create or replace function public.can_manage_org(p_org uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select private.is_org_owner(p_org);
$$;

-- ---------------------------------------------------------------------------
-- Data deletion (PDPL): erase one customer's personal data on request.
-- ---------------------------------------------------------------------------
create or replace function public.erase_session_personal_data(p_session uuid) returns void
language plpgsql security definer set search_path = '' as $$
declare s public.queue_sessions;
begin
  select * into s from public.queue_sessions where id = p_session;
  if not found or not private.can_manage_branch(s.branch_id) then raise exception 'not_found'; end if;
  update public.queue_sessions set customer_name = null, customer_phone = null, notes = null,
    pii_purged_at = now(), token_revoked_at = coalesce(token_revoked_at, now()), version = version + 1
  where id = p_session;
  delete from public.push_subscriptions where session_id = p_session;
  perform private.audit(s.organization_id, 'session.erase_personal_data', 'queue_session', p_session::text);
end $$;

-- ---------------------------------------------------------------------------
-- Analytics (owners: all branches; managers: their branches)
-- ---------------------------------------------------------------------------
create or replace function public.org_analytics(p_org uuid, p_branch uuid, p_from date, p_to date) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare
  v_branches uuid[];
  v_result jsonb;
begin
  if not private.is_org_manager(p_org) and not private.is_platform_admin() then raise exception 'forbidden'; end if;
  if p_to < p_from or p_to - p_from > 366 then raise exception 'invalid_range'; end if;

  select array_agg(b.id) into v_branches from public.branches b
  where b.organization_id = p_org
    and (p_branch is null or b.id = p_branch)
    and (private.is_org_owner(p_org) or private.is_platform_admin() or private.can_manage_branch(b.id));
  if v_branches is null then v_branches := '{}'; end if;

  with s as (
    select q.*, b.name as branch_name,
      extract(epoch from (coalesce(q.notified_at, q.arrived_at) - q.created_at)) / 60.0 as wait_min,
      extract(epoch from (coalesce(q.acknowledged_at, q.arrived_at) - q.notified_at)) as response_sec,
      extract(hour from (q.created_at at time zone b.timezone))::int as local_hour
    from public.queue_sessions q join public.branches b on b.id = q.branch_id
    where q.branch_id = any (v_branches) and q.service_date between p_from and p_to
  )
  select jsonb_build_object(
    'totals', (select jsonb_build_object(
        'customers', count(*),
        'completed', count(*) filter (where status = 'completed'),
        'no_show', count(*) filter (where status = 'no_show'),
        'cancelled', count(*) filter (where status = 'cancelled'),
        'active', count(*) filter (where status in ('waiting','notified','acknowledged','arrived','postponed')),
        'avg_wait_minutes', round(avg(wait_min) filter (where wait_min >= 0)::numeric, 1),
        'avg_response_seconds', round(avg(response_sec) filter (where response_sec >= 0)::numeric, 0),
        'no_show_rate', round(coalesce(count(*) filter (where status = 'no_show')::numeric / nullif(count(*), 0), 0), 4),
        'cancellation_rate', round(coalesce(count(*) filter (where status = 'cancelled')::numeric / nullif(count(*), 0), 0), 4)
      ) from s),
    'daily', coalesce((select jsonb_agg(d order by d.day) from (
        select service_date as day, count(*) as customers,
          count(*) filter (where status = 'completed') as completed,
          count(*) filter (where status = 'no_show') as no_show,
          count(*) filter (where status = 'cancelled') as cancelled,
          round(avg(wait_min) filter (where wait_min >= 0)::numeric, 1) as avg_wait_minutes
        from s group by service_date) d), '[]'::jsonb),
    'hourly', coalesce((select jsonb_agg(h order by h.hour) from (
        select local_hour as hour, count(*) as customers from s group by local_hour) h), '[]'::jsonb),
    'branches', coalesce((select jsonb_agg(x order by x.customers desc) from (
        select branch_id, branch_name, count(*) as customers,
          round(avg(wait_min) filter (where wait_min >= 0)::numeric, 1) as avg_wait_minutes,
          round(avg(response_sec) filter (where response_sec >= 0)::numeric, 0) as avg_response_seconds,
          round(coalesce(count(*) filter (where status = 'no_show')::numeric / nullif(count(*), 0), 0), 4) as no_show_rate
        from s group by branch_id, branch_name) x), '[]'::jsonb)
  ) into v_result;
  return v_result;
end $$;

-- ---------------------------------------------------------------------------
-- Platform administration (super admin)
-- ---------------------------------------------------------------------------
create or replace function private.assert_platform_admin() returns void
language plpgsql stable security definer set search_path = '' as $$
begin
  if not private.is_platform_admin() then raise exception 'forbidden'; end if;
end $$;

create or replace function public.admin_set_org_status(p_org uuid, p_status public.org_status, p_reason text) returns void
language plpgsql security definer set search_path = '' as $$
begin
  perform private.assert_platform_admin();
  update public.organizations set status = p_status,
    suspended_reason = case when p_status = 'suspended' then left(p_reason, 300) end
  where id = p_org;
  if not found then raise exception 'not_found'; end if;
  perform private.audit(p_org, 'admin.org.' || p_status::text, 'organization', p_org::text, jsonb_build_object('reason', p_reason));
end $$;

create or replace function public.admin_update_subscription(
  p_org uuid, p_plan_code text, p_status public.subscription_status, p_interval public.billing_interval,
  p_trial_ends_at timestamptz, p_period_end timestamptz, p_grace_ends_at timestamptz
) returns void
language plpgsql security definer set search_path = '' as $$
declare v_plan uuid;
begin
  perform private.assert_platform_admin();
  select id into v_plan from public.subscription_plans where code = p_plan_code;
  if v_plan is null then raise exception 'plan_not_found'; end if;
  insert into public.subscriptions (organization_id, plan_id, status, billing_interval, trial_ends_at,
                                    current_period_start, current_period_end, grace_period_ends_at)
  values (p_org, v_plan, p_status, p_interval, p_trial_ends_at, now(), p_period_end, p_grace_ends_at)
  on conflict (organization_id) do update set
    plan_id = excluded.plan_id, status = excluded.status, billing_interval = excluded.billing_interval,
    trial_ends_at = excluded.trial_ends_at, current_period_end = excluded.current_period_end,
    grace_period_ends_at = excluded.grace_period_ends_at;
  perform private.audit(p_org, 'admin.subscription.update', 'organization', p_org::text,
    jsonb_build_object('plan', p_plan_code, 'status', p_status, 'interval', p_interval, 'period_end', p_period_end));
end $$;

-- Records a payment received outside an online gateway (bank transfer, invoice) and extends the period.
create or replace function public.admin_record_payment(
  p_org uuid, p_amount_minor int, p_currency text, p_interval public.billing_interval, p_reference text, p_note text
) returns uuid
language plpgsql security definer set search_path = '' as $$
declare
  s public.subscriptions;
  v_start timestamptz;
  v_end timestamptz;
  v_id uuid;
begin
  perform private.assert_platform_admin();
  select * into s from public.subscriptions where organization_id = p_org for update;
  if not found then raise exception 'not_found'; end if;
  v_start := greatest(now(), coalesce(s.current_period_end, now()));
  v_end := v_start + case when p_interval = 'annual' then interval '1 year' else interval '1 month' end;
  update public.subscriptions set status = 'active', billing_interval = p_interval,
    current_period_start = v_start, current_period_end = v_end, grace_period_ends_at = null
  where id = s.id;
  insert into public.billing_records (organization_id, subscription_id, plan_id, amount_minor, currency, status,
                                      description, billing_interval, period_start, period_end, payment_provider,
                                      provider_ref, paid_at, created_by)
  values (p_org, s.id, s.plan_id, p_amount_minor, coalesce(upper(p_currency), 'SAR'), 'paid', left(p_note, 300),
          p_interval, v_start, v_end, 'manual', left(p_reference, 120), now(), auth.uid())
  returning id into v_id;
  perform private.audit(p_org, 'admin.payment.record', 'billing_record', v_id::text,
    jsonb_build_object('amount_minor', p_amount_minor, 'interval', p_interval, 'period_end', v_end));
  return v_id;
end $$;

create or replace function public.admin_upsert_plan(p_plan jsonb) returns uuid
language plpgsql security definer set search_path = '' as $$
declare v_id uuid;
begin
  perform private.assert_platform_admin();
  insert into public.subscription_plans (code, name_en, name_ar, description_en, description_ar, price_monthly_minor,
    price_annual_minor, currency, trial_days, max_branches, max_staff, monthly_notification_limit, features,
    is_active, is_public, sort_order)
  values (
    p_plan ->> 'code', p_plan ->> 'name_en', p_plan ->> 'name_ar', p_plan ->> 'description_en', p_plan ->> 'description_ar',
    (p_plan ->> 'price_monthly_minor')::int, (p_plan ->> 'price_annual_minor')::int,
    coalesce(p_plan ->> 'currency', 'SAR'), coalesce((p_plan ->> 'trial_days')::int, 14),
    coalesce((p_plan ->> 'max_branches')::int, 1), coalesce((p_plan ->> 'max_staff')::int, 3),
    (p_plan ->> 'monthly_notification_limit')::int, coalesce(p_plan -> 'features', '{}'::jsonb),
    coalesce((p_plan ->> 'is_active')::boolean, true), coalesce((p_plan ->> 'is_public')::boolean, true),
    coalesce((p_plan ->> 'sort_order')::int, 0)
  )
  on conflict (code) do update set
    name_en = excluded.name_en, name_ar = excluded.name_ar, description_en = excluded.description_en,
    description_ar = excluded.description_ar, price_monthly_minor = excluded.price_monthly_minor,
    price_annual_minor = excluded.price_annual_minor, currency = excluded.currency, trial_days = excluded.trial_days,
    max_branches = excluded.max_branches, max_staff = excluded.max_staff,
    monthly_notification_limit = excluded.monthly_notification_limit, features = excluded.features,
    is_active = excluded.is_active, is_public = excluded.is_public, sort_order = excluded.sort_order
  returning id into v_id;
  perform private.audit(null, 'admin.plan.upsert', 'subscription_plan', v_id::text, p_plan);
  return v_id;
end $$;

create or replace function public.admin_set_setting(p_key text, p_value jsonb) returns void
language plpgsql security definer set search_path = '' as $$
begin
  perform private.assert_platform_admin();
  if p_key not in ('default_plan_code', 'grace_period_days', 'self_signup_enabled', 'maintenance_banner',
                   'public_registration_rate_per_minute') then
    raise exception 'unknown_setting';
  end if;
  insert into public.platform_settings (key, value, updated_by) values (p_key, p_value, auth.uid())
  on conflict (key) do update set value = excluded.value, updated_by = excluded.updated_by, updated_at = now();
  perform private.audit(null, 'admin.setting.update', 'platform_setting', p_key, jsonb_build_object('value', p_value));
end $$;

create or replace function public.admin_platform_stats() returns jsonb
language plpgsql stable security definer set search_path = '' as $$
begin
  perform private.assert_platform_admin();
  return jsonb_build_object(
    'organizations', (select count(*) from public.organizations),
    'organizations_active', (select count(*) from public.organizations where status = 'active'),
    'organizations_suspended', (select count(*) from public.organizations where status = 'suspended'),
    'branches', (select count(*) from public.branches where is_active),
    'staff', (select count(*) from public.organization_memberships where is_active),
    'subscriptions', (select coalesce(jsonb_object_agg(st, n), '{}'::jsonb) from (
        select public.subscription_state(o.id) st, count(*) n from public.organizations o group by 1) x),
    'sessions_today', (select count(*) from public.queue_sessions where created_at > now() - interval '24 hours'),
    'sessions_30d', (select count(*) from public.queue_sessions where created_at > now() - interval '30 days'),
    'pings_today', (select count(*) from public.queue_events where event_type = 'ping' and created_at > now() - interval '24 hours'),
    'external_messages_30d', (select count(*) from public.notifications
        where channel in ('sms', 'whatsapp') and created_at > now() - interval '30 days'),
    'errors_24h', (select count(*) from public.error_logs where created_at > now() - interval '24 hours'),
    'daily_sessions', coalesce((select jsonb_agg(d order by d.day) from (
        select date_trunc('day', created_at)::date as day, count(*) as sessions from public.queue_sessions
        where created_at > now() - interval '30 days' group by 1) d), '[]'::jsonb)
  );
end $$;

-- Organizations list with derived subscription state, for the super admin console.
create or replace function public.admin_list_organizations(p_search text) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
begin
  perform private.assert_platform_admin();
  return coalesce((select jsonb_agg(row_to_json(x) order by x.created_at desc) from (
    select o.id, o.name, o.slug, o.status, o.suspended_reason, o.created_at, o.contact_email,
      public.subscription_state(o.id) as subscription_state,
      p.code as plan_code, s.status as subscription_status, s.billing_interval, s.trial_ends_at, s.current_period_end,
      (select count(*) from public.branches b where b.organization_id = o.id and b.is_active) as branches,
      (select count(*) from public.organization_memberships m where m.organization_id = o.id and m.is_active) as staff,
      (select count(*) from public.queue_sessions q where q.organization_id = o.id and q.created_at > now() - interval '30 days') as sessions_30d
    from public.organizations o
    left join public.subscriptions s on s.organization_id = o.id
    left join public.subscription_plans p on p.id = s.plan_id
    where p_search is null or o.name ilike '%' || p_search || '%' or o.slug ilike '%' || p_search || '%'
    limit 500
  ) x), '[]'::jsonb);
end $$;

-- Super admin creates an organization for a customer (sales-led onboarding).
create or replace function public.admin_create_organization(
  p_owner uuid, p_name text, p_slug text, p_plan_code text, p_locale text
) returns uuid
language plpgsql security definer set search_path = '' as $$
declare v_org uuid;
begin
  perform private.assert_platform_admin();
  if exists (select 1 from public.organizations where slug = lower(p_slug)) then raise exception 'slug_taken'; end if;
  insert into public.organizations (name, slug, default_locale, created_by, contact_email)
  values (btrim(p_name), lower(p_slug), case when p_locale = 'en' then 'en' else 'ar' end, auth.uid(),
          (select email from auth.users where id = p_owner))
  returning id into v_org;
  insert into public.organization_memberships (organization_id, user_id, role, created_by)
  values (v_org, p_owner, 'owner', auth.uid());
  insert into public.branches (organization_id, name) values (v_org, btrim(p_name));
  perform private.start_subscription(v_org, p_plan_code);
  perform private.audit(v_org, 'admin.org.create', 'organization', v_org::text, jsonb_build_object('owner', p_owner));
  return v_org;
end $$;

grant execute on function
  public.create_organization(text, text, text, text), public.create_branch(uuid, text), public.rotate_branch_key(uuid),
  public.upsert_staff_member(uuid, uuid, public.org_role, uuid[], boolean), public.can_manage_org(uuid),
  public.erase_session_personal_data(uuid), public.org_analytics(uuid, uuid, date, date),
  public.admin_set_org_status(uuid, public.org_status, text),
  public.admin_update_subscription(uuid, text, public.subscription_status, public.billing_interval, timestamptz, timestamptz, timestamptz),
  public.admin_record_payment(uuid, int, text, public.billing_interval, text, text),
  public.admin_upsert_plan(jsonb), public.admin_set_setting(text, jsonb), public.admin_platform_stats(),
  public.admin_list_organizations(text), public.admin_create_organization(uuid, text, text, text, text)
to authenticated;

-- ---------------------------------------------------------------------------
-- Realtime
-- ---------------------------------------------------------------------------
-- Staff dashboards subscribe to row changes (RLS-filtered) on queue_sessions.
alter publication supabase_realtime add table public.queue_sessions;
alter table public.queue_sessions replica identity full;

-- Guests have no database identity, so they receive content-free broadcast signals and then re-read
-- their own state through the token-authenticated API:
--   ping:s:<session id>      this session changed (status/version only, no personal data)
--   ping:b:<branch public key>  the branch queue changed (positions may have moved)
create or replace function private.broadcast_session_change() returns trigger
language plpgsql security definer set search_path = '' as $$
declare v_key text;
begin
  if tg_op = 'UPDATE' and new.version = old.version and new.status = old.status then return null; end if;
  begin
    perform realtime.send(
      jsonb_build_object('status', new.status, 'version', new.version, 'ping_count', new.ping_count),
      'changed', 'ping:s:' || new.id::text, false);
    select public_key into v_key from public.branches where id = new.branch_id;
    perform realtime.send(jsonb_build_object('t', 'q'), 'queue', 'ping:b:' || v_key, false);
  exception when others then
    -- Realtime must never block a queue operation; clients also poll as a fallback.
    raise warning 'ping realtime broadcast failed: %', sqlerrm;
  end;
  return null;
end $$;

create trigger trg_broadcast after insert or update on public.queue_sessions
for each row execute function private.broadcast_session_change();

-- ---------------------------------------------------------------------------
-- Scheduled jobs (pg_cron is available on Supabase; skipped silently where it is not)
-- ---------------------------------------------------------------------------
do $$
begin
  create extension if not exists pg_cron;
  perform cron.schedule('ping-response-timeouts', '* * * * *', 'select public.process_response_timeouts()');
  perform cron.schedule('ping-purge-personal-data', '17 3 * * *', 'select public.purge_expired_personal_data()');
exception when others then
  raise notice 'pg_cron not available (%); schedule process_response_timeouts and purge_expired_personal_data externally', sqlerrm;
end $$;

-- ---------------------------------------------------------------------------
-- Storage bucket for business logos (public read, writes via server with service role)
-- ---------------------------------------------------------------------------
do $$
begin
  insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
  values ('logos', 'logos', true, 524288, array['image/png', 'image/jpeg', 'image/webp'])
  on conflict (id) do nothing;
exception when undefined_table then
  raise notice 'storage schema not present';
end $$;

-- ---------------------------------------------------------------------------
-- Default configuration (prices intentionally NULL: set them in the super admin console)
-- ---------------------------------------------------------------------------
insert into public.platform_settings (key, value) values
  ('default_plan_code', '"trial"'),
  ('grace_period_days', '7'),
  ('self_signup_enabled', 'true'),
  ('public_registration_rate_per_minute', '20')
on conflict (key) do nothing;

insert into public.subscription_plans (code, name_en, name_ar, trial_days, max_branches, max_staff,
  monthly_notification_limit, features, sort_order, is_public)
values
  ('trial', 'Trial', 'تجريبي', 14, 1, 3, 50,
   '{"analytics": true, "csv_export": false, "sms": true, "whatsapp": true, "custom_branding": true, "web_push": true}', 0, false),
  ('starter', 'Starter', 'المبتدئ', 14, 1, 5, 200,
   '{"analytics": true, "csv_export": false, "sms": true, "whatsapp": false, "custom_branding": false, "web_push": true}', 1, true),
  ('business', 'Business', 'الأعمال', 14, 5, 25, 1000,
   '{"analytics": true, "csv_export": true, "sms": true, "whatsapp": true, "custom_branding": true, "web_push": true}', 2, true),
  ('enterprise', 'Enterprise', 'المؤسسات', 30, 100, 500, null,
   '{"analytics": true, "csv_export": true, "sms": true, "whatsapp": true, "custom_branding": true, "web_push": true}', 3, true)
on conflict (code) do nothing;

-- ---------------------------------------------------------------------------
-- Lock down internal helpers: only the predicates used by RLS policies are executable by users.
-- ---------------------------------------------------------------------------
revoke execute on all functions in schema private from public, anon, authenticated;
grant execute on function
  private.is_platform_admin(), private.org_role(uuid), private.is_org_member(uuid), private.is_org_owner(uuid),
  private.is_org_manager(uuid), private.has_branch_access(uuid), private.can_manage_branch(uuid),
  private.shares_org_as_manager(uuid)
to authenticated;
