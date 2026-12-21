import { NextResponse } from "next/server";
import { createServiceClient } from "@/lib/supabase/server";
import { errorResponse } from "@/lib/errors";
import { parseJson } from "@/lib/api";
import { clientIp, assertSameOrigin } from "@/lib/request";
import { guestNonce, loadGuestView } from "@/lib/guest";
import { guestRespondSchema } from "@/lib/validation";

type P = { params: Promise<{ token: string }> };

export async function POST(req: Request, { params }: P) {
  try {
    assertSameOrigin(req);
    const nonce = await guestNonce((await params).token, clientIp(req), 30);
    const { action } = await parseJson(req, guestRespondSchema);
    const { error } = await createServiceClient().rpc("guest_respond", {
      p_nonce: nonce,
      p_action: action === "cancel" ? "guest_cancel" : action,
    });
    if (error) throw error;
    return NextResponse.json(await loadGuestView(nonce));
  } catch (err) {
    return errorResponse(err);
  }
}
