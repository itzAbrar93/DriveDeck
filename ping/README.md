# PING — Your turn. One Ping.

PING replaces physical restaurant and service-desk buzzers with the customer's own phone. Customers join a
queue (QR code, link, or at the counter) with no app and no account. When staff press **Ping**, only that
customer's phone lights up with a full-screen "Your turn is ready!" alert, sound and vibration, and their
answer ("I'm coming" / "I need more time") appears on every staff screen in real time.

PING is a multi-tenant SaaS: one deployment serves any number of businesses, each with branches, staff
and a subscription plan.

| Area | What's there |
|---|---|
| Customer buzzer (`/s/<token>`) | Ticket, position, people ahead, ETA, live connection state, alert unlock, wake lock, web push, I'm coming / more time / leave |
| Self-registration (`/q/<branch key>`) | Name + phone, or anonymous; party size; consent; honeypot + rate limits |
| Reception (`/dashboard/queue/<branch>`) | Add / quick ticket, Ping, Ping again, Arrived, Complete, No-show, Postpone, Requeue, Cancel, Edit, Move, link share (copy, WhatsApp, SMS, QR), history, search, stats |
| Business admin (`/dashboard/*`) | Branches and queue settings, registration QR posters, staff and branch permissions, branding, message templates, analytics + CSV, subscription |
| Super admin (`/admin`) | Organizations, activation/suspension, subscriptions and manual payments, plans and limits, platform settings, audit and error logs, system health |

Arabic (default, RTL) and English, light and dark themes.

## Quick start (local)

Requirements: Node.js 22+, Docker, and the Supabase CLI (`npx supabase`).

```bash
cd ping
npm install
npx supabase start                 # Postgres, Auth, Realtime, Storage on 127.0.0.1:5432x
cp .env.example .env.local         # then fill in the values printed by `supabase start`:
#   NEXT_PUBLIC_SUPABASE_ANON_KEY, SUPABASE_SERVICE_ROLE_KEY
#   GUEST_TOKEN_SECRET=$(node -e "console.log(require('crypto').randomBytes(32).toString('base64url'))")
npm run db:seed                    # demo accounts + "Demo Café" (local only)
npm run dev                        # http://localhost:3000
```

`npm run db:seed` prints the demo logins (password `ping-demo-123`) and the branch registration link:

| Account | Role |
|---|---|
| `admin@ping.local` | PING super admin |
| `owner@demo.ping.local` | Business owner |
| `manager@demo.ping.local` | Branch manager |
| `reception@demo.ping.local` | Receptionist |

Try it: sign in as reception on a laptop, open the registration link on a phone (or a second browser),
join, then press **Ping**.

> **Development-only messaging.** Without SMS/WhatsApp credentials those channels are off. Setting
> `PING_DEV_MESSAGE_LOG=true` (ignored in production) prints messages to the server console and records
> them with provider `dev-log` and status `skipped` — they are never shown or counted as sent.
> See [DEPLOYMENT.md](DEPLOYMENT.md#notification-channels) to activate real providers.

## Scripts

| Command | Purpose |
|---|---|
| `npm run dev` / `build` / `start` | Next.js |
| `npm run lint` / `typecheck` | ESLint, TypeScript |
| `npm test` | Unit tests (tokens, phone numbers, CSV, lifecycle, validation) |
| `npm run test:integration` | Database security and concurrency tests against local Supabase |
| `npm run test:e2e` | Playwright: staff + customer browsers end to end |
| `npm run test:all` | Everything above |
| `npm run db:reset` / `db:seed` | Re-apply migrations / seed demo data |

## Testing

Integration and e2e tests need the local stack (`npx supabase start`) and `.env.local`; they create
throwaway organizations with random names and refuse to run against a non-local Supabase URL.

What is covered:

- **Isolation:** cross-tenant reads/writes/RPCs, anonymous access, branch-level access for receptionists and
  managers, deactivated staff, admin-only functions, column privileges (`guest_nonce`).
- **Concurrency:** 40 simultaneous registrations (unique, gap-free tickets), queue size limit under
  concurrency, two staff pinging the same customer (exactly one ping), stale-version edits, 150-session load.
- **Lifecycle:** the TypeScript state machine is checked against the database's, full lifecycle
  timestamps/actors/events, postpone → no-show → requeue, invalid transitions, cooldown.
- **Guests:** only own fields returned, revoked/expired links, idempotent acknowledgement, more time, leaving,
  response-timeout no-shows, personal-data purge, rate limiting.
- **End to end (real browsers):** QR registration → live staff card → targeted PING (other customers not
  alerted) → acknowledgement; refresh / close & reopen; offline → reconnect; double-click PING; no-show and
  cancel reflected on the phone; walk-in full cycle; forged links; auth and origin checks; role redirects.

Device notes that automated tests cannot prove are in [ARCHITECTURE.md](ARCHITECTURE.md#mobile-browser-realities).

## Documentation

- [ARCHITECTURE.md](ARCHITECTURE.md) — components, realtime design, notification pipeline, mobile limits
- [DATABASE.md](DATABASE.md) — schema, state machine, functions, RLS
- [SECURITY.md](SECURITY.md) — threat model, controls, PDPL
- [DEPLOYMENT.md](DEPLOYMENT.md) — production setup, providers, payments, cron
- [ROADMAP.md](ROADMAP.md) · [CHANGELOG.md](CHANGELOG.md)

## Repository layout

```
ping/
  src/app/            routes (App Router): (auth), s/, q/, dashboard/, admin/, api/
  src/components/     ui/, buzzer/, queue/, register/, brand/, charts/
  src/lib/            auth, tokens, validation, notifications/, payments/, i18n/, supabase/
  supabase/           config + SQL migrations (schema, RLS, functions, jobs)
  tests/              unit/, integration/, e2e/
  public/             service worker (web push), brand assets
```
