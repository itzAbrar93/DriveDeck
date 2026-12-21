-- Authorization helpers and Row Level Security.
-- Helpers live in the unexposed "private" schema so they cannot be called through the Data API,
-- but policies (evaluated as the calling role) can use them.

create schema if not exists private;
grant usage on schema private to authenticated, service_role;

create or replace function private.is_platform_admin() returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.platform_admins where user_id = auth.uid());
$$;

create or replace function private.org_role(p_org uuid) returns public.org_role
language sql stable security definer set search_path = '' as $$
  select m.role from public.organization_memberships m
  where m.organization_id = p_org and m.user_id = auth.uid() and m.is_active;
$$;

create or replace function private.is_org_member(p_org uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select private.org_role(p_org) is not null;
$$;

create or replace function private.is_org_owner(p_org uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select coalesce(private.org_role(p_org) = 'owner', false);
$$;

-- Owner or manager: may see colleagues, analytics and branch settings.
create or replace function private.is_org_manager(p_org uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select coalesce(private.org_role(p_org) in ('owner', 'manager'), false);
$$;

create or replace function private.has_branch_access(p_branch uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (
    select 1
    from public.branches b
    join public.organization_memberships m
      on m.organization_id = b.organization_id and m.user_id = auth.uid() and m.is_active
    where b.id = p_branch
      and (
        m.role = 'owner'
        or exists (select 1 from public.branch_memberships bm where bm.branch_id = b.id and bm.user_id = auth.uid())
      )
  );
$$;

create or replace function private.can_manage_branch(p_branch uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (
    select 1
    from public.branches b
    join public.organization_memberships m
      on m.organization_id = b.organization_id and m.user_id = auth.uid() and m.is_active
    where b.id = p_branch
      and (
        m.role = 'owner'
        or (m.role = 'manager' and exists (
          select 1 from public.branch_memberships bm where bm.branch_id = b.id and bm.user_id = auth.uid()))
      )
  );
$$;

create or replace function private.shares_org_as_manager(p_user uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (
    select 1 from public.organization_memberships mine
    join public.organization_memberships theirs on theirs.organization_id = mine.organization_id
    where mine.user_id = auth.uid() and mine.is_active and mine.role in ('owner', 'manager')
      and theirs.user_id = p_user
  );
$$;

create or replace function private.audit(
  p_org uuid, p_action text, p_target_type text, p_target_id text, p_data jsonb default '{}'::jsonb
) returns void
language sql security definer set search_path = '' as $$
  insert into public.audit_logs (organization_id, actor_user_id, action, target_type, target_id, data)
  values (p_org, auth.uid(), p_action, p_target_type, p_target_id, coalesce(p_data, '{}'::jsonb));
$$;

grant execute on all functions in schema private to authenticated, service_role;

-- ---------------------------------------------------------------------------
-- Privileges: start from nothing, then grant precisely. RLS applies on top.
-- ---------------------------------------------------------------------------
revoke all on all tables in schema public from anon, authenticated;
revoke all on all sequences in schema public from anon, authenticated;
revoke execute on all functions in schema public from anon, authenticated, public;
alter default privileges in schema public revoke all on tables from anon, authenticated;
alter default privileges in schema public revoke execute on functions from anon, authenticated, public;

grant select on public.subscription_plans to anon, authenticated;
grant select on
  public.platform_admins, public.profiles, public.organizations, public.subscriptions,
  public.billing_records, public.organization_memberships, public.branches, public.branch_memberships,
  public.queue_sessions, public.queue_events, public.notification_templates, public.notifications,
  public.audit_logs, public.error_logs, public.platform_settings
to authenticated;

grant update (full_name, locale) on public.profiles to authenticated;
grant update (name, logo_url, brand_color, default_locale, contact_email, contact_phone, data_retention_days)
  on public.organizations to authenticated;
grant update (
  name, address, timezone, is_active, accepting_customers, operating_hours, ticket_prefix,
  self_registration_enabled, allow_anonymous, require_phone, ask_party_size, max_party_size, max_queue_size,
  eta_mode, avg_service_minutes, service_points, alert_sound, response_timeout_seconds, timeout_action,
  ping_cooldown_seconds, auto_sms_on_ping, auto_whatsapp_on_ping
) on public.branches to authenticated;
grant insert, update, delete on public.notification_templates to authenticated;

-- ---------------------------------------------------------------------------
-- Row Level Security
-- ---------------------------------------------------------------------------
alter table public.platform_admins enable row level security;
alter table public.platform_settings enable row level security;
alter table public.subscription_plans enable row level security;
alter table public.profiles enable row level security;
alter table public.organizations enable row level security;
alter table public.subscriptions enable row level security;
alter table public.billing_records enable row level security;
alter table public.organization_memberships enable row level security;
alter table public.branches enable row level security;
alter table public.branch_memberships enable row level security;
alter table public.ticket_counters enable row level security;
alter table public.queue_sessions enable row level security;
alter table public.queue_events enable row level security;
alter table public.notification_templates enable row level security;
alter table public.notifications enable row level security;
alter table public.push_subscriptions enable row level security;
alter table public.audit_logs enable row level security;
alter table public.error_logs enable row level security;
alter table public.rate_limits enable row level security;

create policy platform_admins_select on public.platform_admins for select to authenticated
  using (user_id = (select auth.uid()) or (select private.is_platform_admin()));

create policy platform_settings_select on public.platform_settings for select to authenticated
  using ((select private.is_platform_admin()));

create policy plans_select_public on public.subscription_plans for select to anon
  using (is_active and is_public);
create policy plans_select_auth on public.subscription_plans for select to authenticated
  using (is_active or (select private.is_platform_admin()));

create policy profiles_select on public.profiles for select to authenticated
  using (id = (select auth.uid()) or private.shares_org_as_manager(id) or (select private.is_platform_admin()));
create policy profiles_update on public.profiles for update to authenticated
  using (id = (select auth.uid())) with check (id = (select auth.uid()));

create policy orgs_select on public.organizations for select to authenticated
  using (private.is_org_member(id) or (select private.is_platform_admin()));
create policy orgs_update on public.organizations for update to authenticated
  using (private.is_org_owner(id)) with check (private.is_org_owner(id));

create policy subscriptions_select on public.subscriptions for select to authenticated
  using (private.is_org_member(organization_id) or (select private.is_platform_admin()));

create policy billing_select on public.billing_records for select to authenticated
  using (private.is_org_owner(organization_id) or (select private.is_platform_admin()));

create policy memberships_select on public.organization_memberships for select to authenticated
  using (
    user_id = (select auth.uid())
    or private.is_org_manager(organization_id)
    or (select private.is_platform_admin())
  );

create policy branches_select on public.branches for select to authenticated
  using (private.has_branch_access(id) or (select private.is_platform_admin()));
create policy branches_update on public.branches for update to authenticated
  using (private.can_manage_branch(id)) with check (private.can_manage_branch(id));

create policy branch_memberships_select on public.branch_memberships for select to authenticated
  using (
    user_id = (select auth.uid())
    or private.is_org_manager(organization_id)
    or (select private.is_platform_admin())
  );

create policy sessions_select on public.queue_sessions for select to authenticated
  using (private.has_branch_access(branch_id));

create policy events_select on public.queue_events for select to authenticated
  using (private.has_branch_access(branch_id));

create policy notifications_select on public.notifications for select to authenticated
  using (private.has_branch_access(branch_id));

create policy templates_select on public.notification_templates for select to authenticated
  using (private.is_org_member(organization_id));
create policy templates_insert on public.notification_templates for insert to authenticated
  with check (private.is_org_owner(organization_id));
create policy templates_update on public.notification_templates for update to authenticated
  using (private.is_org_owner(organization_id)) with check (private.is_org_owner(organization_id));
create policy templates_delete on public.notification_templates for delete to authenticated
  using (private.is_org_owner(organization_id));

create policy audit_select on public.audit_logs for select to authenticated
  using ((organization_id is not null and private.is_org_owner(organization_id)) or (select private.is_platform_admin()));

create policy error_logs_select on public.error_logs for select to authenticated
  using ((select private.is_platform_admin()));

-- ticket_counters, push_subscriptions and rate_limits have no policies: only SECURITY DEFINER
-- functions and the service role touch them.

-- ---------------------------------------------------------------------------
-- Automatic audit trail for configuration changes
-- ---------------------------------------------------------------------------
create or replace function private.audit_row_change() returns trigger
language plpgsql security definer set search_path = '' as $$
declare
  v_changes jsonb := '{}'::jsonb;
  v_old jsonb := to_jsonb(old);
  v_new jsonb := to_jsonb(new);
  k text;
begin
  for k in select jsonb_object_keys(v_new) loop
    if k not in ('updated_at') and v_old -> k is distinct from v_new -> k then
      v_changes := v_changes || jsonb_build_object(k, jsonb_build_object('from', v_old -> k, 'to', v_new -> k));
    end if;
  end loop;
  if v_changes <> '{}'::jsonb then
    insert into public.audit_logs (organization_id, actor_user_id, action, target_type, target_id, data)
    values (
      case when tg_table_name = 'organizations' then new.id else (v_new ->> 'organization_id')::uuid end,
      auth.uid(), tg_table_name || '.update', tg_table_name, new.id::text, v_changes
    );
  end if;
  return new;
end $$;

create trigger trg_audit after update on public.organizations for each row execute function private.audit_row_change();
create trigger trg_audit after update on public.branches for each row execute function private.audit_row_change();
create trigger trg_audit after update on public.subscriptions for each row execute function private.audit_row_change();
create trigger trg_audit after update on public.subscription_plans for each row execute function private.audit_row_change();
