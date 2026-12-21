# Database

PostgreSQL on Supabase. Everything is defined in `supabase/migrations/` and applied in order:

| Migration | Contents |
|---|---|
| `…01_core_schema.sql` | Enums, tables, constraints, indexes, `updated_at` triggers, profile creation on sign-up |
| `…02_authz_rls.sql` | `private` helper predicates, privileges, RLS policies, audit triggers |
| `…03_queue_functions.sql` | Session creation, state machine, staff/guest/service functions, timeouts, retention, rate limits |
| `…04_tenancy_admin.sql` | Organizations, branches, staff, analytics, super-admin functions, Realtime, pg_cron, storage, seed plans |
| `…05_service_helpers.sql` | Service-only helpers (user lookup, health) |
| `…06_privilege_hardening.sql` | Removes PUBLIC execute from functions; hides `guest_nonce` from staff |

Apply locally with `npx supabase db reset`; in production with `npx supabase db push` (see DEPLOYMENT.md).

## Entities

```
organizations ─┬─ subscriptions ── subscription_plans
               ├─ billing_records
               ├─ organization_memberships ── auth.users / profiles
               ├─ notification_templates
               └─ branches ─┬─ branch_memberships ── auth.users
                            ├─ ticket_counters
                            └─ queue_sessions ─┬─ queue_events
                                               ├─ notifications
                                               └─ push_subscriptions
platform_admins · platform_settings · audit_logs · error_logs · rate_limits
```

| Table | Purpose |
|---|---|
| `organizations` | Tenant: name, slug, branding, locale, status (active/suspended), `data_retention_days` |
| `subscription_plans` | Plan catalogue: prices in minor units (nullable — no hardcoded pricing), trial days, `max_branches`, `max_staff`, `monthly_notification_limit`, `features` (jsonb flags) |
| `subscriptions` | One per organization: plan, status, interval, trial/period/grace dates, provider references |
| `billing_records` | Payments and invoices (manual or gateway) |
| `organization_memberships` | User ↔ organization with role `owner` / `manager` / `receptionist`, active flag |
| `branch_memberships` | Which branches a manager/receptionist may access (owners see all) |
| `branches` | Location + all queue settings: ticket prefix, limits, service points, default service minutes, ping cooldown, response timeout + action, alert sound, auto SMS/WhatsApp, self-registration options, `public_key` (registration link), timezone, hours |
| `ticket_counters` | Daily ticket sequence per branch |
| `queue_sessions` | One customer visit (see below) |
| `queue_events` | Append-only history: every creation, transition, move, edit, ping, response, with actor |
| `notifications` | Every message attempt (channel, provider, status, error, actor) |
| `notification_templates` | Per-organization message text per kind and locale |
| `push_subscriptions` | Web Push endpoints per session (max 3) |
| `platform_admins`, `platform_settings` | PING operators and platform configuration |
| `audit_logs`, `error_logs` | Administrative audit trail; server errors |
| `rate_limits` | Fixed-window counters shared by all app instances |

### `queue_sessions`

Key columns: `branch_id`, `service_date` (branch-local), `ticket_number`/`ticket_code`, optional
`customer_name`, `customer_phone` (E.164), `party_size`, `notes`, `source` (staff/qr/link), `status`,
`sort_key` (queue order), `version` (optimistic concurrency), `guest_nonce` (unique, server-only),
`token_expires_at`, `token_revoked_at`, `ping_count`, `last_pinged_at`/`by`, `customer_response`,
timestamps for every stage (`created_at`, `notified_at`, `acknowledged_at`, `arrived_at`, `completed_at`,
`postponed_at`, `no_show_at`, `cancelled_at`), `created_by`, `consent_at`, `pii_purged_at`.

Constraints include unique `(branch_id, service_date, ticket_number)`, unique `guest_nonce`, and checks on
party size, lengths and phone format. Indexes support the board (`branch_id, service_date, status,
sort_key`), phone duplicate checks and analytics.

## Queue state machine

```
             ┌──────── ping (again) ────────┐
             ▼                              │
 waiting ──ping──► notified ──coming──► acknowledged ──arrive──► arrived ──complete──► completed
   │  ▲              │  │                    │                     │
   │  │ requeue      │  └─ more_time / postpone ─► postponed ──ping─┘ (back to notified)
   │  └──────────────┼───────────── no_show ◄── (waiting/notified/acknowledged/postponed)
   └── cancel / guest_cancel ─► cancelled (from any active state)
```

| Action | Allowed from | To |
|---|---|---|
| ping | waiting, notified, acknowledged, postponed | notified |
| arrive | waiting, notified, acknowledged, postponed | arrived |
| complete | notified, acknowledged, arrived | completed |
| postpone | waiting, notified, acknowledged | postponed |
| no_show | waiting, notified, acknowledged, postponed | no_show |
| requeue | postponed, no_show | waiting (back of the queue) |
| cancel | any active state | cancelled |
| coming (guest) | notified, acknowledged (idempotent) | acknowledged |
| more_time (guest) | notified, acknowledged | postponed |
| guest_cancel | waiting, notified, acknowledged, postponed | cancelled |

`completed`, `cancelled`, `no_show` are terminal (only `no_show → requeue` re-opens). Terminal links
expire within 2 hours. Defined once in `private.allowed_from` / `private.target_status`;
`tests/integration/queue.test.ts` asserts the UI copy matches.

## Functions (API surface)

All are `SECURITY DEFINER` with `search_path = ''`, check authorization themselves, and raise a stable
error code as the exception message (mapped to HTTP status in `src/lib/errors.ts`).

| Caller | Functions |
|---|---|
| Staff (`authenticated`) | `staff_create_session`, `staff_transition`, `staff_update_session`, `staff_move_session`, `staff_rotate_link`, `staff_log_notification`, `notification_usage`, `erase_session_personal_data`, `org_analytics` |
| Owners | `create_organization`, `create_branch`, `rotate_branch_key`, `upsert_staff_member` |
| Super admins | `admin_set_org_status`, `admin_update_subscription`, `admin_record_payment`, `admin_upsert_plan`, `admin_set_setting`, `admin_platform_stats`, `admin_list_organizations`, `admin_create_organization` |
| Server only (`service_role`) | `public_register`, `guest_get_session`, `guest_respond`, `guest_save_push_subscription`, `service_log_notification`, `process_response_timeouts`, `purge_expired_personal_data`, `rate_limit_hit`, `service_find_user_by_email`, `service_health` |

Concurrency controls:
- **Creation:** `pg_advisory_xact_lock` per branch → exact queue limits, gap-free ticket numbers.
- **Transitions/edits/moves:** `SELECT … FOR UPDATE` + `version` check → conflicting staff actions get
  `conflict` instead of silently overwriting; ping cooldown blocks accidental repeats.
- **Plan limits:** per-organization advisory lock when adding branches/staff.
- **Timeout job:** `FOR UPDATE SKIP LOCKED`.

## Row Level Security

RLS is enabled on every table. `anon` has no table access except public, active plans; `authenticated`
gets `SELECT` plus a few column-level `UPDATE` grants, and policies built from `private` predicates:
`is_platform_admin()`, `is_org_member(org)`, `is_org_owner(org)`, `is_org_manager(org)`,
`has_branch_access(branch)`, `can_manage_branch(branch)`. Inserts and status changes go through the
functions above, not direct writes. `guest_nonce` is excluded from staff column privileges.

## Scheduled jobs (pg_cron)

| Job | Schedule | Function |
|---|---|---|
| `ping-response-timeouts` | every minute | `process_response_timeouts()` |
| `ping-purge-personal-data` | daily 03:17 UTC | `purge_expired_personal_data()` — clears name/phone/notes after the organization's retention period, revokes links, drops push subscriptions, prunes rate limits and old error logs |

Without pg_cron, call `POST /api/cron/timeouts` and `/api/cron/purge` with `Authorization: Bearer $CRON_SECRET`.

## Realtime

`queue_sessions` is in the `supabase_realtime` publication with `REPLICA IDENTITY FULL` (staff
`postgres_changes`). Trigger `broadcast_session_change` sends empty public broadcasts to
`ping:s:<session id>` and `ping:b:<branch public key>` for guests.
