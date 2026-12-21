import { staffHandler } from "@/lib/api";
import { AppError } from "@/lib/errors";
import { getStaffContext } from "@/lib/auth";
import { isoDate } from "@/lib/time";
import { csvRow } from "@/lib/csv";

/** CSV export of queue history (anonymised: no names or phone numbers). */
export const GET = staffHandler(async ({ req, supabase }) => {
  const ctx = await getStaffContext();
  if (!ctx || ctx.role === "receptionist") throw new AppError("forbidden");
  if (!ctx.subscription.plan.features?.csv_export) throw new AppError("feature_unavailable");
  const url = new URL(req.url);
  const range = url.searchParams.get("range") === "7" ? 7 : url.searchParams.get("range") === "90" ? 90 : 30;
  const branch = url.searchParams.get("branch");
  let q = supabase
    .from("queue_sessions")
    .select("ticket_code, service_date, status, source, party_size, ping_count, created_at, notified_at, acknowledged_at, arrived_at, completed_at, cancelled_at, no_show_at, branches(name)")
    .eq("organization_id", ctx.org.id)
    .gte("service_date", isoDate(range - 1))
    .order("created_at")
    .limit(50000);
  if (branch && /^[0-9a-f-]{36}$/.test(branch)) q = q.eq("branch_id", branch);
  const { data, error } = await q;
  if (error) throw error;
  const cols = ["branch", "ticket_code", "service_date", "status", "source", "party_size", "ping_count", "created_at", "notified_at", "acknowledged_at", "arrived_at", "completed_at", "cancelled_at", "no_show_at"];
  const lines = [cols.join(",")];
  for (const r of data ?? []) {
    const row = r as unknown as Record<string, unknown> & { branches: { name: string } | null };
    lines.push(csvRow(cols.map((c) => (c === "branch" ? row.branches?.name : row[c]))));
  }
  return new Response("\uFEFF" + lines.join("\r\n"), {
    headers: { "Content-Type": "text/csv; charset=utf-8", "Content-Disposition": `attachment; filename="ping-queue-${isoDate(0)}.csv"` },
  });
});
