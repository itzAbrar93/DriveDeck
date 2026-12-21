import { NextResponse } from "next/server";
import { createServiceClient } from "@/lib/supabase/server";
import { errorResponse } from "@/lib/errors";
import { parseJson } from "@/lib/api";
import { clientIp, assertSameOrigin } from "@/lib/request";
import { guestNonce } from "@/lib/guest";
import { pushSubscriptionSchema } from "@/lib/validation";

type P = { params: Promise<{ token: string }> };

export async function POST(req: Request, { params }: P) {
  try {
    assertSameOrigin(req);
    const nonce = await guestNonce((await params).token, clientIp(req), 10);
    const sub = await parseJson(req, pushSubscriptionSchema);
    const { error } = await createServiceClient().rpc("guest_save_push_subscription", {
      p_nonce: nonce,
      p_endpoint: sub.endpoint,
      p_p256dh: sub.keys.p256dh,
      p_auth: sub.keys.auth,
    });
    if (error) throw error;
    return NextResponse.json({ ok: true });
  } catch (err) {
    return errorResponse(err);
  }
}
