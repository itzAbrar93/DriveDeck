import "server-only";
import { createServiceClient } from "@/lib/supabase/server";
import { AppError } from "@/lib/errors";
import { verifyToken } from "@/lib/tokens";
import { rateLimit } from "@/lib/rate-limit";

export interface GuestView {
  id: string;
  ticket_code: string;
  status: import("@/lib/types").QueueStatus;
  version: number;
  customer_name: string | null;
  party_size: number | null;
  ping_count: number;
  last_pinged_at: string | null;
  customer_response: "coming" | "more_time" | null;
  created_at: string;
  position: number | null;
  ahead: number | null;
  eta_minutes: number | null;
  response_timeout_seconds: number;
  alert_sound: "ping" | "chime" | "pulse" | "bell";
  branch: { name: string; public_key: string };
  organization: { name: string; logo_url: string | null; brand_color: string | null; default_locale: "ar" | "en" };
}

/** Verifies the token's MAC (no DB access for forged tokens), rate limits, returns the nonce. */
export async function guestNonce(token: string, ip: string, limit = 120): Promise<string> {
  const nonce = verifyToken(token);
  if (!nonce) throw new AppError("not_found");
  await rateLimit(`guest:${nonce}`, limit, 60);
  await rateLimit(`guest-ip:${ip}`, 1200, 60);
  return nonce;
}

export async function loadGuestView(nonce: string): Promise<GuestView> {
  const { data, error } = await createServiceClient().rpc("guest_get_session", { p_nonce: nonce });
  if (error) throw error;
  return data as GuestView;
}
