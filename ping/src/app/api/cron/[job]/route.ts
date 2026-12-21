import { NextResponse } from "next/server";
import { timingSafeEqual } from "node:crypto";
import { createServiceClient } from "@/lib/supabase/server";

const JOBS: Record<string, string> = { timeouts: "process_response_timeouts", purge: "purge_expired_personal_data" };

/** For hosts without pg_cron: call with `Authorization: Bearer $CRON_SECRET`. */
export async function POST(req: Request, { params }: { params: Promise<{ job: string }> }) {
  const secret = process.env.CRON_SECRET;
  const given = (req.headers.get("authorization") || "").replace(/^Bearer /, "");
  if (!secret || given.length !== secret.length || !timingSafeEqual(Buffer.from(given), Buffer.from(secret))) {
    return NextResponse.json({ error: "forbidden" }, { status: 403 });
  }
  const fn = JOBS[(await params).job];
  if (!fn) return NextResponse.json({ error: "not_found" }, { status: 404 });
  const { data, error } = await createServiceClient().rpc(fn);
  if (error) return NextResponse.json({ error: "internal_error" }, { status: 500 });
  return NextResponse.json({ ok: true, affected: data });
}
