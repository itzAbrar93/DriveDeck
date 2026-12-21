# Changelog

All notable changes to PING. Format: [Keep a Changelog](https://keepachangelog.com/), versions follow SemVer.

## [0.1.0] — 2026-12-21

First complete release covering roadmap phases 1–4.

### Added
- Multi-tenant schema with RLS, queue state machine and concurrency-safe SQL functions; pg_cron jobs for
  response timeouts and personal-data retention.
- Customer buzzer (no app, no account): live position/ETA, full-screen PING alert with sound, vibration and
  flashing tab title, I'm coming / I need more time, leave queue, wake lock, web push.
- Registration by staff, QR code, direct link; anonymous or name + phone with consent; party size.
- Reception board: realtime multi-device sync, Ping / Ping again / Arrived / Complete / No-show / Postpone /
  Requeue / Cancel / Edit / Move, link sharing (copy, WhatsApp, SMS, QR), search, history, stats.
- Business admin: branches and settings, posters, staff and permissions, branding, templates, analytics + CSV,
  subscription view.
- Super admin: organizations, status, subscriptions, manual payments, plans, settings, logs, health.
- Notification providers: Web Push (VAPID), Unifonic, Twilio, WhatsApp Cloud API, development log (non-production).
- Arabic/English with RTL, light/dark themes, original PING brand.
- Unit, integration and Playwright test suites; documentation.

### Security
- Revoked default PUBLIC `EXECUTE` on database functions (anonymous callers could reach
  `public_register` directly, bypassing server rate limits) and hid `guest_nonce` from staff column
  privileges — migration `…06_privilege_hardening.sql`.
- Content-Security-Policy and security headers.

### Fixed (found by the test suites before release)
- Quick tickets and registrations without a party size failed (optional value omitted from the RPC body).
- Web Push was never sent (`web-push` default import was undefined in the server bundle).
- Staff board could drop a realtime event that arrived while a resync was in flight, or one made just after
  subscribing; it now merges by version and resyncs when Realtime confirms the subscription.
