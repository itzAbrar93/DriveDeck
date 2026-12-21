# Architecture

## Overview

```
 Customer phone (browser)            Staff tablet/PC (browser)           PING super admin
   /q/<key>  /s/<token>                 /dashboard/*                         /admin/*
        │  fetch + broadcast               │  Supabase JS (RLS) + postgres_changes
        ▼                                  ▼
 ┌─────────────────────────── Next.js (App Router, Node runtime) ───────────────────────────┐
 │ Route handlers /api/*: validation (zod), same-origin checks, rate limits, HMAC tokens     │
 │ Server components + server actions for dashboards                                        │
 │ Notification service: web push, SMS, WhatsApp (pluggable providers)                      │
 └─────────────────────────────────────────┬─────────────────────────────────────────────────┘
                                           ▼
 ┌──────────────────────────────────────── Supabase ─────────────────────────────────────────┐
 │ Postgres: tenant tables, RLS, SECURITY DEFINER queue functions, pg_cron jobs              │
 │ Auth (staff only) · Realtime (postgres_changes for staff, content-free broadcast for      │
 │ guests) · Storage (logos)                                                                 │
 └───────────────────────────────────────────────────────────────────────────────────────────┘
```

One deployment serves every tenant. Creating a business is a row in `organizations`, not a deployment.

## Principles

1. **The database is the authority.** Every queue mutation is a Postgres function that locks the row,
   checks the caller's branch access, the subscription state, the expected `version` and the state machine,
   then writes the change and a `queue_events` row in one transaction. The UI mirrors the rules only to
   decide which buttons to show (`src/lib/queue/lifecycle.ts`, verified against SQL by a test).
2. **Staff use their own JWT, RLS does the filtering.** Server code calls Supabase as the signed-in user.
   The service role is used only where there is no user (guest token lookups, public registration,
   notification logging, inviting staff) and always after the server has authorized the request.
3. **Guests never touch the database directly.** A guest holds a signed token; the server verifies the
   HMAC, then calls a service-only function that returns that one session's display fields.

## Main flows

### Registration
- **Staff:** `POST /api/sessions` → `staff_create_session` (branch access checked in SQL).
- **QR / link:** `/q/<branch public_key>` → `POST /api/public/register` → origin check, per-IP/day/branch
  rate limits, honeypot → `public_register` (service role) → branch must be active, accepting,
  self-registration enabled; consent required when name/phone given.
- Both go through `private.create_session`: per-branch advisory lock (exact queue limits and ordering),
  daily ticket counter (`A-001`…), duplicate active phone check, 24-hour token expiry.
- The server creates a random nonce, stores it, and returns `/s/<nonce>.<hmac>`.

### Ping
1. Staff press **Ping** → `POST /api/sessions/:id/action {action:"ping", version}`.
2. `staff_transition` → `apply_transition`: row lock, version check (prevents two staff double-pinging),
   per-branch cooldown (prevents accidental repeats), status → `notified`, `ping_count + 1`, event row.
3. A trigger broadcasts a **content-free** message on `ping:s:<session id>` and `ping:b:<branch key>`.
4. After the response is sent, `after()` runs the notification pipeline: web push to the session's
   subscriptions and, if the branch enabled them and credentials exist, SMS/WhatsApp. Every attempt is
   logged in `notifications` with provider and status.
5. The customer's page receives the broadcast, refetches its own session through the token API, sees
   `ping_count` increased and shows the full-screen alert (sound, vibration, title flashing).
6. "I'm coming" / "I need more time" → `POST /api/guest/:token/respond` → `guest_respond`; the staff board
   updates through `postgres_changes`.

### Real-time design
- **Staff:** `postgres_changes` on `queue_sessions` filtered by branch, which Realtime authorizes with the
  user's JWT and RLS (column privileges keep `guest_nonce` out of payloads). The board also resyncs when the
  subscription is confirmed, on reconnect/visibility/online events and every 30 s, merging rows by
  `version` so a late snapshot never overwrites a newer event.
- **Guests:** public broadcast topics carry no data at all — only "something changed". The page then asks
  the server for its own view. Topic names are not secret by design; knowing one reveals nothing.
  The page also polls every 15 s, so a dropped socket can delay but not lose an update.
- **Timeouts:** `process_response_timeouts` (pg_cron, every minute) applies the branch's timeout action
  (none / postpone / no-show) to pings that went unanswered.

### Estimated wait
`ETA = ceil(people_ahead / service_points × service_minutes)`. `service_minutes` is the rolling average
of the branch's last 20 completions in the past 3 hours (at least 3 samples), otherwise the branch's
configured default.

## Notifications

`src/lib/notifications/` — a registry chooses one provider per channel from configured environment
variables; adding a provider means implementing `MessageProvider` and registering it. No core code changes.

| Channel | Providers | Notes |
|---|---|---|
| In-page alert | built-in | Works whenever the page is open and visible |
| Web Push | VAPID (`web-push`) | Android Chrome/Firefox/Edge; iOS 16.4+ only when added to the Home Screen |
| SMS | Unifonic, Twilio | Per plan feature + monthly limit; per branch auto-send toggle |
| WhatsApp | Meta WhatsApp Cloud API | Approved templates required; same limits |
| Development | `dev-log` | Non-production only; logged as `skipped`, never as sent |

Staff can always share the link manually (copy, WhatsApp click-to-chat, SMS app), which needs no
credentials.

## Mobile browser realities

PING is designed around what browsers actually allow, and the customer screen says so:

- **Sound needs a tap.** Browsers block audio until the user interacts. "Enable alerts" plays a short sound,
  which unlocks WebAudio for the session; sounds are synthesized, so there are no files to fetch.
- **iOS Safari has no Vibration API**; the alert falls back to sound, a flashing screen and title.
- **Locked phone / backgrounded browser:** JavaScript is suspended, so no in-page sound or vibration.
  Web Push is the only browser channel that can reach a locked phone — on Android directly, on iOS only
  for a PWA installed to the Home Screen (iOS 16.4+). SMS/WhatsApp are the dependable fallback.
- **Wake Lock** keeps the screen on while waiting where supported (Chrome/Android, Safari 16.4+) and only
  after the customer opts in; it is released when the tab is hidden and re-requested when it returns.
- **Reconnects:** on visibility change, `online`, and channel errors the page refetches; the alert is
  shown for any `ping_count` the device has not yet acknowledged (stored in `localStorage`), so a ping that
  arrived while the page was closed is shown when it reopens.

## Multi-tenancy and roles

| Role | Scope |
|---|---|
| Super admin | `platform_admins`; platform pages and admin functions |
| Owner | Everything in their organization, staff, billing |
| Branch manager | Settings and queue of assigned branches, analytics |
| Receptionist | Queue of assigned branches |
| Guest | Their own session via signed token |

Plans (`subscription_plans`) define limits (branches, staff, messages per month) and feature flags.
`subscription_state()` derives trialing / active / past_due / grace / expired / suspended; queue functions
call `assert_operational`, so an expired or suspended account cannot run queues while its data stays
readable.

## Code map

| Path | Responsibility |
|---|---|
| `src/proxy.ts` | Session refresh, sign-in redirect for private areas |
| `src/lib/auth.ts` | Staff context (org, role, branches, subscription), guards |
| `src/lib/tokens.ts` | Guest token creation and constant-time verification |
| `src/lib/api.ts`, `request.ts`, `errors.ts` | Route wrapper: origin check, auth, per-user rate limit, error mapping |
| `src/lib/guest.ts` | Guest view loading with per-token and per-IP limits |
| `src/components/buzzer/` | Customer UI |
| `src/components/queue/` | Reception board |
| `supabase/migrations/` | Schema, RLS, functions, jobs |
