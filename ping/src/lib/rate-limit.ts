import "server-only";
import { createServiceClient } from "@/lib/supabase/server";
import { AppError } from "@/lib/errors";

/**
 * Fixed-window rate limiter stored in Postgres so it is shared across all server instances.
 * Throws AppError('rate_limited') when the bucket is exhausted.
 */
export async function rateLimit(bucket: string, limit: number, windowSeconds: number) {
  const { data, error } = await createServiceClient().rpc("rate_limit_hit", {
    p_bucket: bucket,
    p_limit: limit,
    p_window_seconds: windowSeconds,
  });
  if (error) {
    // Fail open on limiter outages, but record it: availability of the queue matters more.
    console.error("[ping] rate limiter error", error.message);
    return;
  }
  const res = data as { allowed: boolean; reset_seconds: number };
  if (!res.allowed) throw new AppError("rate_limited", String(res.reset_seconds));
}
