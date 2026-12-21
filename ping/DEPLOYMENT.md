# Deployment

PING is a standard Next.js app (Node runtime) plus a Supabase project. Any Node host works
(Vercel, Render, Fly.io, a container on AWS/GCP/Azure, or your own VM behind a reverse proxy).

## 1. Supabase project

1. Create a project. For Saudi customers choose the closest region your PDPL assessment allows.
2. Link and push the schema:
   ```bash
   npx supabase login
   npx supabase link --project-ref <ref>
   npx supabase db push            # applies supabase/migrations in order
   ```
3. **Extensions:** enable `pg_cron` (Database → Extensions) *before* pushing, so the migration can schedule
   the jobs. If it was enabled later, re-run the `DO` block at the end of `…04_tenancy_admin.sql` or use the
   HTTP cron fallback (step 5).
4. **Auth** (Authentication → Settings / URL configuration):
   - Site URL: `https://<your domain>`; redirect URLs: `https://<your domain>/**`.
   - Enable email confirmations, leaked-password protection, minimum password length ≥ 8.
   - Configure custom SMTP so sign-up and reset emails come from your domain.
   - Optional: MFA for owners and super admins.
5. **Realtime:** nothing to configure; the migration adds `queue_sessions` to the publication.
6. **Storage:** the `logos` bucket is created by the migration (public read, 512 KB, PNG/JPEG/WebP).

### First super admin

Create the operator's account by signing up normally, then in the SQL editor:

```sql
insert into public.platform_admins (user_id)
select id from auth.users where email = 'you@yourcompany.com';
```

Then review **/admin/plans** (set prices, limits and features — the seeded plans have no prices) and
**/admin/settings** (default plan, grace period, self-signup, registration rate).

## 2. Environment variables

Set these in the host's secret store (see `.env.example` for descriptions):

| Variable | Required | Notes |
|---|---|---|
| `NEXT_PUBLIC_APP_URL` | yes | `https://<your domain>`; used in links and QR codes |
| `NEXT_PUBLIC_SUPABASE_URL`, `NEXT_PUBLIC_SUPABASE_ANON_KEY` | yes | Project settings → API |
| `SUPABASE_SERVICE_ROLE_KEY` | yes | Server only |
| `GUEST_TOKEN_SECRET` | yes | ≥ 32 random bytes; changing it invalidates all waiting links |
| `TRUSTED_IP_HEADER` | recommended | e.g. `x-real-ip`, `cf-connecting-ip`, `x-vercel-forwarded-for` |
| `NEXT_PUBLIC_VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT` | recommended | Web Push |
| SMS / WhatsApp variables | optional | See below |
| `CRON_SECRET` | if no pg_cron | For `/api/cron/*` |

Never set `PING_DEV_MESSAGE_LOG` in production (it is ignored when `NODE_ENV=production` anyway).

## 3. Build and run

```bash
npm ci
npm run build
npm start              # listens on $PORT (default 3000)
```

Serve over HTTPS only (required for Wake Lock, Web Push and service workers). Health check:
`GET /api/health` → `200 {"ok":true}`.

## 4. Notification channels

Each channel is off until its credentials are present. **/admin/health** shows which provider is active
and flags development-only ones. Businesses enable automatic SMS/WhatsApp per branch; plans control
whether the feature is available and the monthly message limit.

### Web Push
```bash
npx web-push generate-vapid-keys
```
Set the three `VAPID_*` variables. Works on Android browsers; on iPhone only when the customer adds the
page to the Home Screen (iOS 16.4+).

### SMS — Unifonic (Saudi Arabia) or Twilio
- **Unifonic:** set `UNIFONIC_APP_SID` and an approved `UNIFONIC_SENDER_ID`. Sender names must be
  registered with CST/the provider before use in KSA. Takes precedence over Twilio when set.
- **Twilio:** set `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN` and `TWILIO_FROM` (number or alphanumeric
  sender) or `TWILIO_MESSAGING_SERVICE_SID`.

### WhatsApp Business (Meta Cloud API)
1. Create a Meta app with WhatsApp, verify the business, add a phone number.
2. Create and get approval for two **utility** templates with one body parameter `{{1}}` (the full message
   text), in Arabic and English, named as in `WHATSAPP_TEMPLATE_LINK` / `WHATSAPP_TEMPLATE_PING`.
3. Set `WHATSAPP_ACCESS_TOKEN` (system-user permanent token) and `WHATSAPP_PHONE_NUMBER_ID`.

### Adding another provider
Implement `MessageProvider` in `src/lib/notifications/providers/`, register it in `registry.ts` behind its
environment variables. Nothing else changes.

## 5. Scheduled jobs

With pg_cron (default), nothing to do: timeouts run every minute and the personal-data purge daily.
Check **/admin/health → Scheduled jobs**.

Without pg_cron, call these from any scheduler (Vercel Cron, GitHub Actions, cron + curl):

```bash
curl -X POST -H "Authorization: Bearer $CRON_SECRET" https://<domain>/api/cron/timeouts   # every minute
curl -X POST -H "Authorization: Bearer $CRON_SECRET" https://<domain>/api/cron/purge      # daily
```

## 6. Payments

PING ships with the **manual** provider: businesses pay by bank transfer or invoice, and a super admin
records the payment in **/admin/organizations/<id>** (extends the period, writes a billing record).
Subscription states (trial → active → past due → grace → expired, plus suspension) are enforced by the
database regardless of provider.

To add an online gateway (e.g. Moyasar, Tap, HyperPay, PayTabs, Stripe):
1. Implement `PaymentProvider` in `src/lib/payments/` (`createCheckout`, `parseWebhook`).
2. Add `POST /api/billing/webhook/<provider>` that verifies the signature, then records the payment using
   the same logic as `admin_record_payment` (service role).
3. Return it from `activePaymentProvider()` when its credentials are set, and add a "Pay now" action on
   `/dashboard/billing`.

## 7. Operations checklist

- [ ] HTTPS, custom domain, `NEXT_PUBLIC_APP_URL` matches it
- [ ] Email confirmations + SMTP configured
- [ ] Super admin created; plans priced and limits reviewed
- [ ] pg_cron jobs visible in /admin/health (or HTTP cron configured)
- [ ] `TRUSTED_IP_HEADER` set for your proxy/CDN
- [ ] VAPID keys set; SMS/WhatsApp credentials if offered
- [ ] Supabase backups / PITR enabled
- [ ] Error monitoring: review **/admin/logs**; forward host logs to your log platform
- [ ] Privacy notice reviewed by counsel; DPA template ready for businesses
- [ ] `npm run test:all` green against a staging project before each release

## Scaling notes

- Stateless app servers; scale horizontally. Rate limits and all queue state live in Postgres.
- Hot paths are indexed per branch and day. A busy branch generates a few writes per customer; Supabase
  Realtime fan-out is per branch (staff) and per session (guests).
- `queue_events` and `notifications` grow forever by design (history); partition by month or archive when
  very large.
