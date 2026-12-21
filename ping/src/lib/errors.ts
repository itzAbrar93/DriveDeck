import { NextResponse } from "next/server";

/** Stable error codes raised by database functions (see supabase/migrations) and the API. */
export const ERROR_STATUS: Record<string, number> = {
  forbidden: 403,
  not_found: 404,
  conflict: 409,
  invalid_transition: 409,
  ping_cooldown: 429,
  rate_limited: 429,
  queue_full: 409,
  already_in_queue: 409,
  not_accepting: 409,
  branch_unavailable: 404,
  org_suspended: 403,
  subscription_inactive: 402,
  plan_limit_branches: 402,
  plan_limit_staff: 402,
  plan_limit_notifications: 402,
  feature_unavailable: 402,
  phone_required: 422,
  details_required: 422,
  consent_required: 422,
  invalid_party_size: 422,
  invalid_input: 422,
  slug_taken: 409,
  already_has_organization: 409,
  signup_disabled: 403,
  cannot_assign_owner: 422,
  cannot_change_self: 422,
  cannot_change_owner: 422,
  invalid_branch: 422,
  channel_unavailable: 503,
  unauthenticated: 401,
};

export class AppError extends Error {
  constructor(public code: string, public detail?: string) {
    super(code);
  }
}

/** Extracts a known error code from a Supabase/PostgREST error or thrown value. */
export function errorCode(err: unknown): string {
  if (err instanceof AppError) return err.code;
  const msg = typeof err === "object" && err && "message" in err ? String((err as { message: unknown }).message) : String(err);
  return msg in ERROR_STATUS ? msg : "internal_error";
}

export function errorResponse(err: unknown) {
  const code = errorCode(err);
  const status = ERROR_STATUS[code] ?? 500;
  const hint = typeof err === "object" && err && "hint" in err ? (err as { hint?: string }).hint : undefined;
  if (status === 500) console.error("[ping] unexpected error", err);
  return NextResponse.json({ error: code, ...(hint && status !== 500 ? { hint } : {}) }, { status });
}
