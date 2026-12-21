# Security

## Reporting

Report vulnerabilities privately to the PING operators (set a `security@` address for your deployment).
Do not open public issues for security problems.

## Threat model (summary)

| Actor | Must not be able to |
|---|---|
| Anonymous internet user | Read any tenant data; enumerate sessions; flood a queue; call internal functions |
| Guest (waiting customer) | See any other customer's data; act on another session; keep access after the session ends |
| Staff of tenant A | See or change tenant B; act outside assigned branches; escalate role |
| Owner | Change platform settings, plans or their own subscription |
| Compromised browser session | Make cross-site requests on a staff member's behalf |

## Controls

### Tenant isolation
- Row Level Security on every table; policies use `private` predicates (`is_org_member`,
  `has_branch_access`, …) that are not callable for anything else.
- All writes go through `SECURITY DEFINER` functions with `search_path = ''` that re-check membership,
  branch access, role, subscription state and plan limits inside the transaction.
- Default PUBLIC `EXECUTE` is revoked on every function; `anon` can execute none. Service-only functions
  are granted only to `service_role`.
- Covered by `tests/integration/isolation.test.ts` (cross-tenant reads, writes, RPCs, anonymous access,
  branch-level restrictions, deactivated staff, admin functions, plan limits, suspension).

### Guest access
- Waiting link = `nonce.mac`: 144-bit random nonce + HMAC-SHA256 (truncated to 144 bits) keyed by
  `GUEST_TOKEN_SECRET`. The MAC is verified in constant time before any database access; only the nonce is
  stored, and staff cannot read it (column privileges), so database contents alone cannot forge links.
- Guest functions return only the session's own display fields (ticket, status, position, ETA, own name,
  branch/business display data). Other customers' data and phone numbers are never returned — asserted by
  tests that check the exact key set.
- Links expire (24 h; 2 h after the visit ends), can be rotated by staff (old link stops immediately), and
  are revoked when personal data is purged.
- Guest realtime messages contain no data; guests refetch through the token API.
- `/s/*` responses send `Cache-Control: no-store` and `Referrer-Policy: no-referrer`.

### Abuse protection
- Postgres-backed rate limits (work across instances): public registration per IP per minute
  (configurable), per IP per day, per branch; guest API per token and per IP; staff API per user.
- Honeypot field and consent requirement on self-registration; per-branch queue size limit and one active
  place per phone number per branch; party size cap.
- Ping cooldown per branch and optimistic `version` checks prevent duplicate/conflicting staff actions.

### Web application
- Input validated with zod on the server; text is length-limited and stripped of control characters and
  angle brackets; phone numbers normalized to E.164; UUIDs and enums checked. React escapes output.
- State-changing API routes reject cross-origin `Origin` headers; auth cookies are `SameSite=Lax`.
- Headers: Content-Security-Policy (self + Supabase only, `frame-ancestors 'none'`, `object-src 'none'`),
  HSTS, `X-Frame-Options: DENY`, `nosniff`, strict Referrer-Policy, restrictive Permissions-Policy.
- Logo uploads: PNG/JPEG/WebP only, verified by magic bytes, 512 KB max (no SVG).
- CSV exports contain no names or phone numbers and neutralize spreadsheet formulas.
- Errors return stable codes; internals are logged to `error_logs`, not sent to clients.
- `/api/cron/*` requires `CRON_SECRET` (constant-time comparison).

### Authentication and sessions
- Staff authenticate with Supabase Auth (email + password, minimum length 8, reset by email).
  Access tokens expire after 1 hour; refresh tokens rotate with reuse detection.
- Deactivating a staff member removes access on the next request (RLS checks `is_active`).
  Sign-out revokes the refresh token.
- **Production:** enable email confirmations and leaked-password protection, consider MFA for owners and
  super admins, and set SMTP (see DEPLOYMENT.md).

### Secrets
- All secrets come from environment variables (`.env.example` documents them); `.env.local` is
  gitignored. `SUPABASE_SERVICE_ROLE_KEY`, `GUEST_TOKEN_SECRET`, provider tokens and `CRON_SECRET` are
  server-only (`server-only` imports guard the modules that read them).
- Rotating `GUEST_TOKEN_SECRET` invalidates all outstanding waiting links.

### Audit
- `audit_logs` records organization, branch, subscription and plan changes (trigger-based), staff changes,
  admin actions (status, subscription, payments, plans, settings) and personal-data erasure, with actor.
- `queue_events` keeps the full history of every session (who pinged, when, responses, moves, edits).

## Personal data and the Saudi PDPL

PING processes customer data on behalf of each business (the business is the controller, the PING
operator the processor). Built-in measures:

- **Minimization:** customers can join anonymously; name and phone are optional per branch settings.
- **Consent:** self-registration with a name or phone requires an explicit consent checkbox, recorded in
  `consent_at`. A privacy notice is at `/privacy`.
- **Purpose limitation:** phone numbers are used only for the waiting link and turn notifications.
- **Retention:** each organization sets `data_retention_days` (default 90); a daily job clears names,
  phone numbers and notes and revokes links, keeping only anonymous statistics.
- **Erasure on request:** staff can erase a customer's personal data immediately ("Erase personal data"),
  which is audited.
- **Access control and logging** as above; analytics and exports are anonymized.

Operators remain responsible for: a data processing agreement with each business, hosting region choice
(Supabase region), breach notification procedures, and records of processing. Review cross-border transfer
rules if the database is hosted outside Saudi Arabia.

## Known limitations

- `script-src 'unsafe-inline'` is required by the inline theme script and Next.js inline payloads; moving to
  nonce-based CSP is on the roadmap.
- Guest broadcast topics are public by design (they carry no data); an observer who knows a session id can
  only learn that "something changed".
- Rate limiting by IP depends on a trustworthy client-IP header; set `TRUSTED_IP_HEADER` for your host.
