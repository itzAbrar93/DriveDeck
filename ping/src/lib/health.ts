import "server-only";
import { createServiceClient } from "@/lib/supabase/server";
import { serverEnv } from "@/lib/env";
import { providerStatus } from "@/lib/notifications/registry";

export async function checkHealth() {
  const started = Date.now();
  const db = createServiceClient();
  const { data, error } = await db.rpc("service_health");
  const dbLatency = Date.now() - started;
  let realtime = false;
  try {
    const r = await fetch(`${serverEnv.supabaseUrl}/realtime/v1/api/ping`, { signal: AbortSignal.timeout(3000) });
    realtime = r.ok;
  } catch {
    realtime = false;
  }
  return {
    ok: !error && realtime,
    database: { ok: !error, latencyMs: dbLatency, info: data as { version: string; db_size_bytes: number; jobs: { name: string; schedule: string; active: boolean; last_status: string | null; last_run: string | null }[] | null } | null },
    realtime: { ok: realtime },
    providers: providerStatus(),
  };
}
