-- Privilege hardening (found by tests/integration/isolation.test.ts).
--
-- 1. PostgreSQL grants EXECUTE on new functions to PUBLIC. Migration 2 tried to remove that with
--    ALTER DEFAULT PRIVILEGES IN SCHEMA public, but per-schema defaults can only add to the global
--    defaults, never take away, so functions created afterwards were callable by anon. That let anyone
--    call public_register directly and skip the server's rate limiting. Revoke and fix the default.
-- 2. guest_nonce is only ever needed by the server. Staff keep column-level SELECT on every other column.

alter default privileges revoke execute on functions from public;
alter default privileges in schema public revoke execute on functions from anon, authenticated;

revoke execute on all functions in schema public from public, anon;

-- Trigger functions and service-only helpers are not for signed-in users either.
revoke execute on function
  public.touch_updated_at(), public.handle_new_user(),
  public.public_register(text, text, text, int, boolean, text, public.session_source),
  public.guest_get_session(text), public.guest_respond(text, text),
  public.guest_save_push_subscription(text, text, text, text),
  public.service_log_notification(uuid, public.notification_channel, text, public.notification_status, text, text, text, uuid),
  public.process_response_timeouts(), public.purge_expired_personal_data(),
  public.rate_limit_hit(text, int, int)
from authenticated;

do $$
declare cols text;
begin
  select string_agg(quote_ident(column_name), ', ' order by ordinal_position) into cols
  from information_schema.columns
  where table_schema = 'public' and table_name = 'queue_sessions' and column_name <> 'guest_nonce';
  execute 'revoke select on public.queue_sessions from authenticated';
  execute format('grant select (%s) on public.queue_sessions to authenticated', cols);
end $$;
