# Roadmap

Scope stays on replacing physical buzzers and running waiting queues: no booking, POS, CRM, loyalty or
inventory.

## Phase 1 — Working MVP ✅
- [x] Architecture, Supabase schema and migrations, RLS
- [x] Staff authentication (sign up, sign in, reset), onboarding (business + first branch)
- [x] Tenants, branches, branch-level staff access
- [x] Registration: staff (named or quick ticket), QR code, direct link, name + phone, anonymous, party size
- [x] Customer buzzer: position, ahead, ETA, live status, alert unlock, wake lock, cancel
- [x] Reception board with real-time sync across devices
- [x] Targeted PING with sound, vibration, full-screen alert; I'm coming / I need more time
- [x] Lifecycle with valid transitions, timestamps, history, duplicate/conflict prevention
- [x] Link sharing: copy, WhatsApp, SMS app, QR

## Phase 2 — Business management ✅
- [x] Owner dashboard: branches, queue/ETA/notification settings, operating hours
- [x] Staff management and branch permissions
- [x] Branding (logo, colour), message templates (AR/EN)
- [x] Printable registration posters and QR codes, key rotation
- [x] Analytics: volume, waits, response time, no-show and cancellation rates, peak hours, branch comparison; CSV

## Phase 3 — Commercial SaaS ✅
- [x] Super admin: organizations, activation/suspension, subscriptions, manual payments, audit
- [x] Plans with prices (no hardcoded pricing), limits and feature flags; trials, grace periods
- [x] Usage limits enforced in the database (branches, staff, monthly messages)
- [x] Platform statistics, settings, maintenance banner, logs, system health
- [x] Modular payment provider interface (manual provider shipped)

## Phase 4 — Production readiness ✅ (initial)
- [x] Security review: privilege hardening, CSP and security headers, rate limits, token design
- [x] Automated unit, integration (security + concurrency) and end-to-end tests
- [x] Web Push, SMS (Unifonic, Twilio), WhatsApp Cloud API providers behind configuration
- [x] Error logging, health endpoint, cron fallback, deployment documentation

## Next
- [ ] Online payment gateway (Moyasar / Tap / HyperPay) with webhook and self-service checkout
- [ ] Delivery status webhooks from SMS/WhatsApp providers
- [ ] Nonce-based CSP (drop `'unsafe-inline'` scripts)
- [ ] Error monitoring integration (e.g. Sentry) behind an env variable
- [ ] Load test of a single branch at peak (hundreds of customers, many staff screens) on hosted Supabase
- [ ] Manual device matrix run before launch: iOS Safari (16, 17, 18), iOS Home Screen PWA, Android Chrome,
      Samsung Internet — sound unlock, vibration, wake lock, push while locked
- [ ] Optional customer-facing display screen ("now serving") per branch
- [ ] Data export/deletion request workflow for businesses (PDPL data subject requests)
- [ ] Move PING to its own repository (`ping`)
