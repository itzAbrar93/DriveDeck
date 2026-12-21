import { NextResponse } from "next/server";
import { createServiceClient } from "@/lib/supabase/server";

/** Liveness/readiness probe for load balancers and uptime monitors. Exposes no details. */
export async function GET() {
  const { error } = await createServiceClient().from("platform_settings").select("key").limit(1);
  return NextResponse.json({ ok: !error }, { status: error ? 503 : 200 });
}
