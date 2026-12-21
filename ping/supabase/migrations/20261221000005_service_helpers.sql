-- Service-role helpers used by server code after it has authorized the caller.

create or replace function public.service_find_user_by_email(p_email text) returns uuid
language sql stable security definer set search_path = '' as $$
  select id from auth.users where lower(email) = lower(btrim(p_email)) limit 1;
$$;
revoke execute on function public.service_find_user_by_email(text) from public, anon, authenticated;
grant execute on function public.service_find_user_by_email(text) to service_role;

-- Health probe for the super admin console.
create or replace function public.service_health() returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare v_jobs jsonb;
begin
  begin
    select coalesce(jsonb_agg(jsonb_build_object('name', j.jobname, 'schedule', j.schedule, 'active', j.active,
      'last_status', (select d.status from cron.job_run_details d where d.jobid = j.jobid order by d.start_time desc limit 1),
      'last_run', (select d.start_time from cron.job_run_details d where d.jobid = j.jobid order by d.start_time desc limit 1))), '[]'::jsonb)
    into v_jobs from cron.job j where j.jobname like 'ping-%';
  exception when others then
    v_jobs := null;
  end;
  return jsonb_build_object('now', now(), 'version', current_setting('server_version'), 'jobs', v_jobs,
    'db_size_bytes', pg_database_size(current_database()));
end $$;
revoke execute on function public.service_health() from public, anon, authenticated;
grant execute on function public.service_health() to service_role;
