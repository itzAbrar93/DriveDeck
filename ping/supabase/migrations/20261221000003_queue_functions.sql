-- Queue lifecycle. Every mutation of a queue session goes through these functions, which:
--   * authorize the caller (staff: branch access via auth.uid(); guests: token nonce, service role only)
--   * lock the row (SELECT ... FOR UPDATE) and check the expected version (optimistic concurrency)
--   * enforce the state machine
--   * append an immutable queue_events row
-- Errors are raised with a stable code in MESSAGE (e.g. 'invalid_transition') for the API to map.

-- ---------------------------------------------------------------------------
-- Settings and subscription state
-- ---------------------------------------------------------------------------
create or replace function private.setting(p_key text, p_default jsonb) returns jsonb
language sql stable security definer set search_path = '' as $$
  select coalesce((select value from public.platform_settings where key = p_key), p_default);
$$;

-- Returns: trialing | active | past_due | grace | expired | suspended
create or replace function public.subscription_state(p_org uuid) returns text
language plpgsql stable security definer set search_path = '' as $$
declare
  o public.organizations;
  s public.subscriptions;
  v_grace_end timestamptz;
begin
  select * into o from public.organizations where id = p_org;
  if not found then return 'expired'; end if;
  if o.status = 'suspended' then return 'suspended'; end if;
  select * into s from public.subscriptions where organization_id = p_org;
  if not found then return 'expired'; end if;

  if s.status = 'trialing' then
    if s.trial_ends_at is null or s.trial_ends_at > now() then return 'trialing'; end if;
    v_grace_end := coalesce(s.grace_period_ends_at, s.trial_ends_at);
    return case when v_grace_end > now() then 'grace' else 'expired' end;
  end if;

  if s.current_period_end is not null and s.current_period_end > now() then
    return case when s.status = 'past_due' then 'past_due' when s.status = 'expired' then 'expired' else 'active' end;
  end if;

  if s.status in ('active', 'past_due') then
    v_grace_end := coalesce(
      s.grace_period_ends_at,
      s.current_period_end + make_interval(days => (private.setting('grace_period_days', '7'::jsonb))::text::int)
    );
    if v_grace_end is not null and v_grace_end > now() then return 'grace'; end if;
  end if;
  return 'expired';
end $$;

create or replace function private.assert_operational(p_org uuid) returns void
language plpgsql stable security definer set search_path = '' as $$
declare v text := public.subscription_state(p_org);
begin
  if v = 'suspended' then raise exception 'org_suspended'; end if;
  if v = 'expired' then raise exception 'subscription_inactive'; end if;
end $$;

create or replace function private.plan_for(p_org uuid) returns public.subscription_plans
language sql stable security definer set search_path = '' as $$
  select p.* from public.subscriptions s join public.subscription_plans p on p.id = s.plan_id
  where s.organization_id = p_org;
$$;

create or replace function public.org_has_feature(p_org uuid, p_feature text) returns boolean
language sql stable security definer set search_path = '' as $$
  select coalesce(((private.plan_for(p_org)).features ->> p_feature)::boolean, false);
$$;

-- ---------------------------------------------------------------------------
-- Positions and estimates
-- ---------------------------------------------------------------------------
create or replace function private.service_minutes(p_branch uuid) returns numeric
language plpgsql stable security definer set search_path = '' as $$
declare
  b public.branches;
  v_avg numeric;
  v_n int;
begin
  select * into b from public.branches where id = p_branch;
  if b.eta_mode = 'rolling' then
    select avg(extract(epoch from (completed_at - coalesce(arrived_at, notified_at))) / 60.0), count(*)
      into v_avg, v_n
    from (
      select completed_at, arrived_at, notified_at from public.queue_sessions
      where branch_id = p_branch and status = 'completed' and completed_at > now() - interval '3 hours'
        and coalesce(arrived_at, notified_at) is not null
      order by completed_at desc limit 20
    ) recent;
    if v_n >= 3 and v_avg is not null then
      return greatest(1, least(240, v_avg));
    end if;
  end if;
  return b.avg_service_minutes;
end $$;

create or replace function private.people_ahead(s public.queue_sessions) returns integer
language sql stable security definer set search_path = '' as $$
  select count(*)::int from public.queue_sessions q
  where q.branch_id = s.branch_id and q.service_date = s.service_date
    and q.status = 'waiting' and q.sort_key < s.sort_key;
$$;

create or replace function private.local_date(p_branch uuid) returns date
language sql stable security definer set search_path = '' as $$
  select (now() at time zone b.timezone)::date from public.branches b where b.id = p_branch;
$$;

-- ---------------------------------------------------------------------------
-- Session creation (shared by staff and public registration)
-- ---------------------------------------------------------------------------
create or replace function private.create_session(
  p_branch uuid, p_name text, p_phone text, p_party int, p_notes text,
  p_source public.session_source, p_nonce text, p_actor uuid, p_consent boolean
) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
  b public.branches;
  v_date date;
  v_number int;
  v_code text;
  v_active int;
  s public.queue_sessions;
begin
  if p_nonce is null or p_nonce !~ '^[A-Za-z0-9_-]{22,64}$' then raise exception 'invalid_nonce'; end if;

  select * into b from public.branches where id = p_branch;
  if not found or not b.is_active then raise exception 'branch_unavailable'; end if;
  perform private.assert_operational(b.organization_id);

  p_name := nullif(btrim(p_name), '');
  p_phone := nullif(regexp_replace(coalesce(p_phone, ''), '[\s()-]', '', 'g'), '');
  p_notes := nullif(btrim(p_notes), '');
  if p_party is not null and (p_party < 1 or p_party > b.max_party_size) then raise exception 'invalid_party_size'; end if;

  -- Serialize creations per branch so queue size limits and ordering are exact.
  perform pg_advisory_xact_lock(hashtextextended('ping.branch:' || p_branch::text, 0));

  v_date := private.local_date(p_branch);

  select count(*) into v_active from public.queue_sessions
  where branch_id = p_branch and service_date = v_date and status in ('waiting', 'notified', 'acknowledged', 'postponed');
  if v_active >= b.max_queue_size then raise exception 'queue_full'; end if;

  if p_phone is not null and exists (
    select 1 from public.queue_sessions
    where branch_id = p_branch and customer_phone = p_phone and service_date = v_date
      and status in ('waiting', 'notified', 'acknowledged', 'postponed')
  ) then
    raise exception 'already_in_queue';
  end if;

  insert into public.ticket_counters as tc (branch_id, service_date, last_number)
  values (p_branch, v_date, 1)
  on conflict (branch_id, service_date) do update set last_number = tc.last_number + 1
  returning last_number into v_number;

  v_code := case when b.ticket_prefix = '' then lpad(v_number::text, 3, '0')
                 else b.ticket_prefix || '-' || lpad(v_number::text, 3, '0') end;

  insert into public.queue_sessions (
    organization_id, branch_id, service_date, ticket_number, ticket_code, customer_name, customer_phone,
    party_size, notes, source, guest_nonce, token_expires_at, created_by, consent_at
  ) values (
    b.organization_id, p_branch, v_date, v_number, v_code, p_name, p_phone,
    p_party, p_notes, p_source, p_nonce, now() + interval '24 hours', p_actor,
    case when p_consent then now() end
  ) returning * into s;

  insert into public.queue_events (organization_id, branch_id, session_id, event_type, to_status, actor_type, actor_user_id, data)
  values (s.organization_id, s.branch_id, s.id, 'created', 'waiting',
          case when p_actor is null then 'guest'::public.actor_type else 'staff'::public.actor_type end,
          p_actor, jsonb_build_object('source', p_source));

  return jsonb_build_object('id', s.id, 'ticket_code', s.ticket_code, 'ticket_number', s.ticket_number,
                            'version', s.version, 'branch_id', s.branch_id, 'organization_id', s.organization_id);
end $$;

create or replace function public.staff_create_session(
  p_branch uuid, p_name text, p_phone text, p_party int, p_notes text, p_nonce text
) returns jsonb
language plpgsql security definer set search_path = '' as $$
begin
  if auth.uid() is null or not private.has_branch_access(p_branch) then raise exception 'forbidden'; end if;
  return private.create_session(p_branch, p_name, p_phone, p_party, p_notes, 'staff', p_nonce, auth.uid(), false);
end $$;

-- Public self-registration (QR code or direct link). Called by the server with the service role only,
-- after rate limiting.
create or replace function public.public_register(
  p_branch_key text, p_name text, p_phone text, p_party int, p_consent boolean, p_nonce text, p_source public.session_source
) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare b public.branches;
begin
  select * into b from public.branches where public_key = p_branch_key;
  if not found or not b.is_active or not b.self_registration_enabled then raise exception 'branch_unavailable'; end if;
  if not b.accepting_customers then raise exception 'not_accepting'; end if;
  if p_source not in ('qr', 'link') then raise exception 'invalid_source'; end if;
  if nullif(btrim(p_phone), '') is null and b.require_phone then raise exception 'phone_required'; end if;
  if not b.allow_anonymous and nullif(btrim(p_name), '') is null and nullif(btrim(p_phone), '') is null then
    raise exception 'details_required';
  end if;
  if (nullif(btrim(p_phone), '') is not null or nullif(btrim(p_name), '') is not null) and not coalesce(p_consent, false) then
    raise exception 'consent_required';
  end if;
  if not b.ask_party_size then p_party := null; end if;
  return private.create_session(b.id, p_name, p_phone, p_party, null, p_source, p_nonce, null, coalesce(p_consent, false));
end $$;

-- ---------------------------------------------------------------------------
-- State machine
-- ---------------------------------------------------------------------------
create or replace function private.allowed_from(p_action text) returns public.queue_status[]
language sql immutable set search_path = '' as $$
  select case p_action
    when 'ping'     then array['waiting','notified','acknowledged','postponed']::public.queue_status[]
    when 'arrive'   then array['waiting','notified','acknowledged','postponed']::public.queue_status[]
    when 'complete' then array['notified','acknowledged','arrived']::public.queue_status[]
    when 'no_show'  then array['waiting','notified','acknowledged','postponed']::public.queue_status[]
    when 'postpone' then array['waiting','notified','acknowledged']::public.queue_status[]
    when 'requeue'  then array['postponed','no_show']::public.queue_status[]
    when 'cancel'   then array['waiting','notified','acknowledged','postponed','arrived']::public.queue_status[]
    -- guest actions
    when 'coming'    then array['notified','acknowledged']::public.queue_status[]
    when 'more_time' then array['notified','acknowledged']::public.queue_status[]
    when 'guest_cancel' then array['waiting','notified','acknowledged','postponed']::public.queue_status[]
    else array[]::public.queue_status[]
  end;
$$;

create or replace function private.target_status(p_action text) returns public.queue_status
language sql immutable set search_path = '' as $$
  select case p_action
    when 'ping' then 'notified'
    when 'arrive' then 'arrived'
    when 'complete' then 'completed'
    when 'no_show' then 'no_show'
    when 'postpone' then 'postponed'
    when 'requeue' then 'waiting'
    when 'cancel' then 'cancelled'
    when 'coming' then 'acknowledged'
    when 'more_time' then 'postponed'
    when 'guest_cancel' then 'cancelled'
  end::public.queue_status;
$$;

create or replace function private.apply_transition(
  p_session uuid, p_action text, p_expected_version int, p_actor_type public.actor_type, p_actor uuid,
  p_data jsonb default '{}'::jsonb
) returns public.queue_sessions
language plpgsql security definer set search_path = '' as $$
declare
  s public.queue_sessions;
  b public.branches;
  v_to public.queue_status;
  v_from public.queue_status;
begin
  select * into s from public.queue_sessions where id = p_session for update;
  if not found then raise exception 'not_found'; end if;
  select * into b from public.branches where id = s.branch_id;

  if p_actor_type <> 'system' then perform private.assert_operational(s.organization_id); end if;

  if p_expected_version is not null and p_expected_version <> s.version then
    raise exception 'conflict' using hint = format('current version is %s', s.version);
  end if;

  v_from := s.status;
  v_to := private.target_status(p_action);
  if v_to is null then raise exception 'unknown_action'; end if;

  -- Idempotent guest acknowledgement (double taps, retries after network loss).
  if p_action = 'coming' and s.status = 'acknowledged' then return s; end if;

  if not (s.status = any (private.allowed_from(p_action))) then
    raise exception 'invalid_transition' using hint = format('%s -> %s', s.status, p_action);
  end if;

  if p_action = 'ping' and s.last_pinged_at is not null
     and s.last_pinged_at > now() - make_interval(secs => b.ping_cooldown_seconds) then
    raise exception 'ping_cooldown' using hint = format('wait %s seconds',
      ceil(b.ping_cooldown_seconds - extract(epoch from (now() - s.last_pinged_at))));
  end if;

  update public.queue_sessions q set
    status = v_to,
    version = q.version + 1,
    ping_count = case when p_action = 'ping' then q.ping_count + 1 else q.ping_count end,
    last_pinged_at = case when p_action = 'ping' then now() else q.last_pinged_at end,
    last_pinged_by = case when p_action = 'ping' then p_actor else q.last_pinged_by end,
    notified_at = case when p_action = 'ping' then now() else q.notified_at end,
    customer_response = case
      when p_action = 'ping' then null
      when p_action = 'coming' then 'coming'
      when p_action = 'more_time' then 'more_time'
      else q.customer_response end,
    responded_at = case when p_action in ('coming', 'more_time') then now()
                        when p_action = 'ping' then null else q.responded_at end,
    acknowledged_at = case when p_action = 'coming' then now() else q.acknowledged_at end,
    arrived_at = case when p_action = 'arrive' then now() else q.arrived_at end,
    completed_at = case when p_action = 'complete' then now() else q.completed_at end,
    postponed_at = case when v_to = 'postponed' then now() else q.postponed_at end,
    no_show_at = case when p_action = 'no_show' then now() when p_action = 'requeue' then null else q.no_show_at end,
    cancelled_at = case when v_to = 'cancelled' then now() else q.cancelled_at end,
    sort_key = case when p_action = 'requeue' then nextval('public.queue_sort_seq') * 1024 else q.sort_key end,
    -- Finished sessions keep a short-lived link so the customer sees the outcome, then it expires.
    token_expires_at = case when v_to in ('completed', 'cancelled', 'no_show')
                            then least(q.token_expires_at, now() + interval '2 hours')
                            when p_action = 'requeue' then greatest(q.token_expires_at, now() + interval '12 hours')
                            else q.token_expires_at end
  where q.id = p_session
  returning * into s;

  insert into public.queue_events (organization_id, branch_id, session_id, event_type, from_status, to_status,
                                   actor_type, actor_user_id, data)
  values (s.organization_id, s.branch_id, s.id, p_action, v_from, v_to, p_actor_type, p_actor,
          coalesce(p_data, '{}'::jsonb) || case when p_action = 'ping' then jsonb_build_object('ping_count', s.ping_count) else '{}'::jsonb end);

  return s;
end $$;

create or replace function public.staff_transition(p_session uuid, p_action text, p_expected_version int)
returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
  v_branch uuid;
  s public.queue_sessions;
begin
  if p_action not in ('ping', 'arrive', 'complete', 'no_show', 'postpone', 'requeue', 'cancel') then
    raise exception 'unknown_action';
  end if;
  select branch_id into v_branch from public.queue_sessions where id = p_session;
  if v_branch is null or auth.uid() is null or not private.has_branch_access(v_branch) then
    raise exception 'not_found';
  end if;
  s := private.apply_transition(p_session, p_action, p_expected_version, 'staff', auth.uid());
  return jsonb_build_object('id', s.id, 'status', s.status, 'version', s.version, 'ping_count', s.ping_count);
end $$;

create or replace function public.staff_update_session(
  p_session uuid, p_expected_version int, p_name text, p_phone text, p_party int, p_notes text
) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
  s public.queue_sessions;
  b public.branches;
begin
  select * into s from public.queue_sessions where id = p_session for update;
  if not found or auth.uid() is null or not private.has_branch_access(s.branch_id) then raise exception 'not_found'; end if;
  perform private.assert_operational(s.organization_id);
  if p_expected_version is not null and s.version <> p_expected_version then raise exception 'conflict'; end if;
  if s.status in ('completed', 'cancelled', 'no_show') then raise exception 'invalid_transition'; end if;
  select * into b from public.branches where id = s.branch_id;
  if p_party is not null and (p_party < 1 or p_party > b.max_party_size) then raise exception 'invalid_party_size'; end if;

  update public.queue_sessions set
    customer_name = nullif(btrim(p_name), ''),
    customer_phone = nullif(regexp_replace(coalesce(p_phone, ''), '[\s()-]', '', 'g'), ''),
    party_size = p_party,
    notes = nullif(btrim(p_notes), ''),
    version = version + 1
  where id = p_session returning * into s;

  insert into public.queue_events (organization_id, branch_id, session_id, event_type, from_status, to_status, actor_type, actor_user_id)
  values (s.organization_id, s.branch_id, s.id, 'edited', s.status, s.status, 'staff', auth.uid());
  return jsonb_build_object('id', s.id, 'status', s.status, 'version', s.version);
end $$;

-- Move a waiting customer within the queue: up/down swaps with the neighbour, top/bottom jumps.
create or replace function public.staff_move_session(p_session uuid, p_direction text, p_expected_version int)
returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
  s public.queue_sessions;
  n public.queue_sessions;
  v_old_pos int;
  v_new_key bigint;
begin
  if p_direction not in ('up', 'down', 'top', 'bottom') then raise exception 'invalid_direction'; end if;
  select * into s from public.queue_sessions where id = p_session;
  if not found or auth.uid() is null or not private.has_branch_access(s.branch_id) then raise exception 'not_found'; end if;
  perform private.assert_operational(s.organization_id);

  perform pg_advisory_xact_lock(hashtextextended('ping.branch:' || s.branch_id::text, 0));
  select * into s from public.queue_sessions where id = p_session for update;
  if p_expected_version is not null and s.version <> p_expected_version then raise exception 'conflict'; end if;
  if s.status <> 'waiting' then raise exception 'invalid_transition'; end if;
  v_old_pos := private.people_ahead(s) + 1;

  if p_direction in ('up', 'down') then
    select * into n from public.queue_sessions q
    where q.branch_id = s.branch_id and q.service_date = s.service_date and q.status = 'waiting'
      and case when p_direction = 'up' then q.sort_key < s.sort_key else q.sort_key > s.sort_key end
    order by case when p_direction = 'up' then -q.sort_key else q.sort_key end
    limit 1 for update;
    if not found then
      return jsonb_build_object('id', s.id, 'status', s.status, 'version', s.version, 'position', v_old_pos);
    end if;
    update public.queue_sessions set sort_key = s.sort_key, version = version + 1 where id = n.id;
    update public.queue_sessions set sort_key = n.sort_key, version = version + 1 where id = s.id returning * into s;
  else
    select case when p_direction = 'top' then min(sort_key) - 1024 else max(sort_key) + 1024 end into v_new_key
    from public.queue_sessions
    where branch_id = s.branch_id and service_date = s.service_date and status = 'waiting';
    update public.queue_sessions set sort_key = v_new_key, version = version + 1 where id = s.id returning * into s;
  end if;

  insert into public.queue_events (organization_id, branch_id, session_id, event_type, from_status, to_status, actor_type, actor_user_id, data)
  values (s.organization_id, s.branch_id, s.id, 'moved', s.status, s.status, 'staff', auth.uid(),
          jsonb_build_object('direction', p_direction, 'from_position', v_old_pos, 'to_position', private.people_ahead(s) + 1));
  return jsonb_build_object('id', s.id, 'status', s.status, 'version', s.version, 'position', private.people_ahead(s) + 1);
end $$;

-- Rotate a guest link (revokes the old one). The server computes the new token from the new nonce.
create or replace function public.staff_rotate_link(p_session uuid, p_nonce text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare s public.queue_sessions;
begin
  if p_nonce is null or p_nonce !~ '^[A-Za-z0-9_-]{22,64}$' then raise exception 'invalid_nonce'; end if;
  select * into s from public.queue_sessions where id = p_session for update;
  if not found or auth.uid() is null or not private.has_branch_access(s.branch_id) then raise exception 'not_found'; end if;
  update public.queue_sessions set guest_nonce = p_nonce, token_revoked_at = null,
    token_expires_at = greatest(token_expires_at, now() + interval '12 hours'), version = version + 1
  where id = p_session returning * into s;
  delete from public.push_subscriptions where session_id = p_session;
  insert into public.queue_events (organization_id, branch_id, session_id, event_type, from_status, to_status, actor_type, actor_user_id)
  values (s.organization_id, s.branch_id, s.id, 'link_rotated', s.status, s.status, 'staff', auth.uid());
  return jsonb_build_object('id', s.id, 'version', s.version);
end $$;

-- Records a notification attempt (in-app, push, SMS, WhatsApp) for history and usage limits.
create or replace function public.staff_log_notification(
  p_session uuid, p_channel public.notification_channel, p_template text, p_status public.notification_status,
  p_provider text, p_provider_message_id text, p_error text
) returns uuid
language plpgsql security definer set search_path = '' as $$
declare
  s public.queue_sessions;
  v_id uuid;
begin
  select * into s from public.queue_sessions where id = p_session;
  if not found or auth.uid() is null or not private.has_branch_access(s.branch_id) then raise exception 'not_found'; end if;
  insert into public.notifications (organization_id, branch_id, session_id, channel, template_key, status, provider,
                                    provider_message_id, error, created_by, sent_at)
  values (s.organization_id, s.branch_id, s.id, p_channel, p_template, p_status, p_provider,
          p_provider_message_id, left(p_error, 500), auth.uid(), case when p_status in ('sent', 'delivered') then now() end)
  returning id into v_id;
  return v_id;
end $$;

-- External messages (SMS + WhatsApp) used this calendar month vs the plan limit.
create or replace function public.notification_usage(p_org uuid) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare
  v_used int;
  v_limit int;
begin
  if not (private.is_org_member(p_org) or private.is_platform_admin() or auth.role() = 'service_role') then
    raise exception 'forbidden';
  end if;
  select count(*) into v_used from public.notifications
  where organization_id = p_org and channel in ('sms', 'whatsapp') and status in ('sent', 'delivered', 'queued')
    and created_at >= date_trunc('month', now());
  v_limit := (private.plan_for(p_org)).monthly_notification_limit;
  return jsonb_build_object('used', v_used, 'limit', v_limit,
                            'remaining', case when v_limit is null then null else greatest(0, v_limit - v_used) end);
end $$;

-- ---------------------------------------------------------------------------
-- Guest access (service role only; the server verifies the token MAC first)
-- ---------------------------------------------------------------------------
create or replace function private.guest_session(p_nonce text) returns public.queue_sessions
language plpgsql stable security definer set search_path = '' as $$
declare s public.queue_sessions;
begin
  select * into s from public.queue_sessions where guest_nonce = p_nonce;
  if not found or s.token_revoked_at is not null or s.token_expires_at < now() then
    raise exception 'not_found';
  end if;
  return s;
end $$;

create or replace function public.guest_get_session(p_nonce text) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare
  s public.queue_sessions;
  b public.branches;
  o public.organizations;
  v_ahead int;
  v_minutes numeric;
begin
  s := private.guest_session(p_nonce);
  select * into b from public.branches where id = s.branch_id;
  select * into o from public.organizations where id = s.organization_id;
  if s.status = 'waiting' then
    v_ahead := private.people_ahead(s);
    v_minutes := ceil(v_ahead::numeric / b.service_points * private.service_minutes(b.id));
  end if;
  -- Only this customer's own, non-sensitive fields are returned. Never other customers' data.
  return jsonb_build_object(
    'id', s.id,
    'ticket_code', s.ticket_code,
    'status', s.status,
    'version', s.version,
    'customer_name', s.customer_name,
    'party_size', s.party_size,
    'ping_count', s.ping_count,
    'last_pinged_at', s.last_pinged_at,
    'customer_response', s.customer_response,
    'created_at', s.created_at,
    'position', case when s.status = 'waiting' then v_ahead + 1 end,
    'ahead', v_ahead,
    'eta_minutes', v_minutes,
    'response_timeout_seconds', b.response_timeout_seconds,
    'alert_sound', b.alert_sound,
    'branch', jsonb_build_object('name', b.name, 'public_key', b.public_key),
    'organization', jsonb_build_object('name', o.name, 'logo_url', o.logo_url, 'brand_color', o.brand_color,
                                       'default_locale', o.default_locale)
  );
end $$;

create or replace function public.guest_respond(p_nonce text, p_action text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare s public.queue_sessions;
begin
  if p_action not in ('coming', 'more_time', 'guest_cancel') then raise exception 'unknown_action'; end if;
  s := private.guest_session(p_nonce);
  s := private.apply_transition(s.id, p_action, null, 'guest', null);
  return jsonb_build_object('id', s.id, 'status', s.status, 'version', s.version);
end $$;

create or replace function public.guest_save_push_subscription(p_nonce text, p_endpoint text, p_p256dh text, p_auth text)
returns void
language plpgsql security definer set search_path = '' as $$
declare s public.queue_sessions;
begin
  s := private.guest_session(p_nonce);
  if (select count(*) from public.push_subscriptions where session_id = s.id) >= 3 then
    delete from public.push_subscriptions where id in (
      select id from public.push_subscriptions where session_id = s.id order by created_at limit 1);
  end if;
  insert into public.push_subscriptions (session_id, endpoint, p256dh, auth)
  values (s.id, p_endpoint, p_p256dh, p_auth)
  on conflict (session_id, endpoint) do update set p256dh = excluded.p256dh, auth = excluded.auth;
end $$;

-- Used by the notification service (service role) to log push/SMS/WhatsApp sent on behalf of staff.
create or replace function public.service_log_notification(
  p_session uuid, p_channel public.notification_channel, p_template text, p_status public.notification_status,
  p_provider text, p_provider_message_id text, p_error text, p_actor uuid
) returns uuid
language sql security definer set search_path = '' as $$
  insert into public.notifications (organization_id, branch_id, session_id, channel, template_key, status, provider,
                                    provider_message_id, error, created_by, sent_at)
  select s.organization_id, s.branch_id, s.id, p_channel, p_template, p_status, p_provider, p_provider_message_id,
         left(p_error, 500), p_actor, case when p_status in ('sent', 'delivered') then now() end
  from public.queue_sessions s where s.id = p_session
  returning id;
$$;

-- ---------------------------------------------------------------------------
-- Scheduled maintenance (pg_cron or an external scheduler with the service role)
-- ---------------------------------------------------------------------------
create or replace function public.process_response_timeouts() returns integer
language plpgsql security definer set search_path = '' as $$
declare
  r record;
  v_count int := 0;
begin
  for r in
    select s.id, b.timeout_action from public.queue_sessions s
    join public.branches b on b.id = s.branch_id
    where s.status = 'notified' and b.timeout_action <> 'none'
      and s.notified_at < now() - make_interval(secs => b.response_timeout_seconds)
    for update of s skip locked
  loop
    perform private.apply_transition(r.id, case when r.timeout_action = 'no_show' then 'no_show' else 'postpone' end,
                                     null, 'system', null, jsonb_build_object('reason', 'response_timeout'));
    v_count := v_count + 1;
  end loop;
  return v_count;
end $$;

create or replace function public.purge_expired_personal_data() returns integer
language plpgsql security definer set search_path = '' as $$
declare v_count int;
begin
  with purged as (
    update public.queue_sessions s set
      customer_name = null, customer_phone = null, notes = null, pii_purged_at = now(),
      token_revoked_at = coalesce(s.token_revoked_at, now())
    from public.organizations o
    where o.id = s.organization_id and s.pii_purged_at is null
      and s.created_at < now() - make_interval(days => o.data_retention_days)
    returning s.id
  ) select count(*) into v_count from purged;

  delete from public.push_subscriptions p using public.queue_sessions s
  where s.id = p.session_id and (s.token_expires_at < now() or s.token_revoked_at is not null);
  delete from public.rate_limits where window_start < now() - interval '1 day';
  delete from public.error_logs where created_at < now() - interval '90 days';
  return v_count;
end $$;

-- ---------------------------------------------------------------------------
-- Rate limiting (fixed window, shared by all app instances)
-- ---------------------------------------------------------------------------
create or replace function public.rate_limit_hit(p_bucket text, p_limit int, p_window_seconds int) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
  v_window timestamptz := to_timestamp(floor(extract(epoch from now()) / p_window_seconds) * p_window_seconds);
  v_hits int;
begin
  insert into public.rate_limits as r (bucket, window_start, hits) values (left(p_bucket, 200), v_window, 1)
  on conflict (bucket, window_start) do update set hits = r.hits + 1
  returning hits into v_hits;
  return jsonb_build_object('allowed', v_hits <= p_limit, 'hits', v_hits,
                            'reset_seconds', ceil(extract(epoch from (v_window + make_interval(secs => p_window_seconds) - now()))));
end $$;

-- ---------------------------------------------------------------------------
-- Grants
-- ---------------------------------------------------------------------------
grant execute on function
  public.subscription_state(uuid), public.org_has_feature(uuid, text),
  public.staff_create_session(uuid, text, text, int, text, text),
  public.staff_transition(uuid, text, int),
  public.staff_update_session(uuid, int, text, text, int, text),
  public.staff_move_session(uuid, text, int),
  public.staff_rotate_link(uuid, text),
  public.staff_log_notification(uuid, public.notification_channel, text, public.notification_status, text, text, text),
  public.notification_usage(uuid)
to authenticated;

grant execute on function
  public.subscription_state(uuid), public.org_has_feature(uuid, text), public.notification_usage(uuid),
  public.public_register(text, text, text, int, boolean, text, public.session_source),
  public.guest_get_session(text), public.guest_respond(text, text),
  public.guest_save_push_subscription(text, text, text, text),
  public.service_log_notification(uuid, public.notification_channel, text, public.notification_status, text, text, text, uuid),
  public.process_response_timeouts(), public.purge_expired_personal_data(),
  public.rate_limit_hit(text, int, int)
to service_role;
