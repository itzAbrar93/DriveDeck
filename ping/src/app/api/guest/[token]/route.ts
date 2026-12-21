import { NextResponse } from "next/server";
import { errorResponse } from "@/lib/errors";
import { clientIp } from "@/lib/request";
import { guestNonce, loadGuestView } from "@/lib/guest";

type P = { params: Promise<{ token: string }> };

export async function GET(req: Request, { params }: P) {
  try {
    const nonce = await guestNonce((await params).token, clientIp(req));
    return NextResponse.json(await loadGuestView(nonce));
  } catch (err) {
    return errorResponse(err);
  }
}
