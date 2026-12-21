import "server-only";
import { createServiceClient } from "@/lib/supabase/server";

/** Records an error in error_logs (visible to super admins) without ever throwing. */
export async function logError(source: string, message: string, context: Record<string, unknown> = {}, level: "warn" | "error" | "fatal" = "error") {
  console.error(`[ping:${source}]`, message, context);
  try {
    await createServiceClient().from("error_logs").insert({ source, message: message.slice(0, 1000), context, level });
  } catch {
    /* ignore */
  }
}
