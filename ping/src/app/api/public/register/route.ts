import { NextResponse } from "next/server";
import { createServiceClient } from "@/lib/supabase/server";
import { AppError, errorResponse } from "@/lib/errors";
import { parseJson } from "@/lib/api";
import { clientIp, assertSameOrigin } from "@/lib/request";
import { rateLimit } from "@/lib/rate-limit";
import { publicRegisterSchema } from "@/lib/validation";
import { newNonce, tokenForNonce } from "@/lib/tokens";

let cachedRate: { value: number; at: number } | null = null;
async function perIpLimit() {
  if (cachedRate && Date.now() - cachedRate.at < 60_000) return cachedRate.value;
  const { data } = await createServiceClient().from("platform_settings").select("value").eq("key", "public_registration_rate_per_minute").maybeSingle();
  const v = Number(data?.value) || 20;
  cachedRate = { value: v, at: Date.now() };
  return v;
}

/** Public self-registration from a branch QR code or link. No authentication; heavily rate limited. */
export async function POST(req: Request) {
  try {
    assertSameOrigin(req);
    const ip = clientIp(req);
    await rateLimit(`register-ip:${ip}`, await perIpLimit(), 60);
    const input = await parseJson(req, publicRegisterSchema);
    if (input.website) throw new AppError("invalid_input"); // honeypot
    await rateLimit(`register-branch:${input.branchKey}`, 300, 60);
    await rateLimit(`register-ip-day:${ip}`, 200, 86_400);

    const nonce = newNonce();
    const { data, error } = await createServiceClient().rpc("public_register", {
      p_branch_key: input.branchKey,
      p_name: input.name,
      p_phone: input.phone,
      p_party: input.partySize,
      p_consent: input.consent,
      p_nonce: nonce,
      p_source: input.source,
    });
    if (error) throw error;
    const created = data as { ticket_code: string };
    return NextResponse.json({ ticket_code: created.ticket_code, path: `/s/${tokenForNonce(nonce)}` });
  } catch (err) {
    return errorResponse(err);
  }
}
