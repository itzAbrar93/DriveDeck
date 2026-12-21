import Link from "next/link";
import { Download } from "lucide-react";
import { requireManager } from "@/lib/auth";
import { createUserClient } from "@/lib/supabase/server";
import { getDict } from "@/lib/i18n/server";
import { isoDate } from "@/lib/time";
import { Card, CardBody, CardHeader, Stat } from "@/components/ui/card";
import { buttonVariants } from "@/components/ui/button";
import { BarChart } from "@/components/charts/bars";
import { cn } from "@/lib/utils";

export const metadata = { title: "Analytics" };

interface Analytics {
  totals: { customers: number; completed: number; no_show: number; cancelled: number; avg_wait_minutes: number | null; avg_response_seconds: number | null; no_show_rate: number; cancellation_rate: number };
  daily: { day: string; customers: number }[];
  hourly: { hour: number; customers: number }[];
  branches: { branch_id: string; branch_name: string; customers: number; avg_wait_minutes: number | null; avg_response_seconds: number | null; no_show_rate: number }[];
}

const pct = (v: number) => `${Math.round(v * 1000) / 10}%`;

export default async function AnalyticsPage({ searchParams }: PageProps<"/dashboard/analytics">) {
  const ctx = await requireManager();
  const d = await getDict();
  const sp = await searchParams;
  const range = sp.range === "7" ? 7 : sp.range === "90" ? 90 : 30;
  const branch = typeof sp.branch === "string" && ctx.branches.some((b) => b.id === sp.branch) ? sp.branch : null;

  if (!ctx.subscription.plan.features?.analytics) {
    return <div className="p-8 text-muted">{d.analytics.locked}</div>;
  }

  const from = isoDate(range - 1);
  const to = isoDate(0);
  const supabase = await createUserClient();
  const { data } = await supabase.rpc("org_analytics", { p_org: ctx.org.id, p_branch: branch, p_from: from, p_to: to });
  const a = data as Analytics | null;
  const qs = (o: Record<string, string | null>) => {
    const p = new URLSearchParams();
    const merged = { range: String(range), branch, ...o };
    for (const [k, v] of Object.entries(merged)) if (v) p.set(k, v);
    return `?${p}`;
  };

  // Fill missing days/hours so the time axis is continuous.
  const days = Array.from({ length: range }, (_, i) => isoDate(range - 1 - i));
  const daily = days.map((day) => ({ key: day, label: day.slice(5), value: a?.daily.find((x) => x.day === day)?.customers ?? 0 }));
  const hourly = Array.from({ length: 24 }, (_, h) => ({ key: String(h), label: `${String(h).padStart(2, "0")}:00`, value: a?.hourly.find((x) => x.hour === h)?.customers ?? 0 }));

  return (
    <div className="mx-auto max-w-6xl space-y-6 p-4 lg:p-8">
      <div className="flex flex-wrap items-center gap-3">
        <h1 className="me-auto text-2xl font-extrabold">{d.analytics.title}</h1>
        {/* Filters: one row above the charts */}
        <div className="flex gap-1 rounded-xl bg-surface-2 p-1">
          {(["7", "30", "90"] as const).map((r) => (
            <Link key={r} href={qs({ range: r })} className={cn("rounded-lg px-3 py-1.5 text-sm font-semibold", String(range) === r ? "bg-surface shadow-sm" : "text-muted")}>
              {r === "7" ? d.analytics.last7 : r === "30" ? d.analytics.last30 : d.analytics.last90}
            </Link>
          ))}
        </div>
        {ctx.branches.length > 1 && (
          <div className="flex flex-wrap gap-1 rounded-xl bg-surface-2 p-1">
            <Link href={qs({ branch: null })} className={cn("rounded-lg px-3 py-1.5 text-sm font-semibold", !branch ? "bg-surface shadow-sm" : "text-muted")}>{d.analytics.allBranches}</Link>
            {ctx.branches.map((b) => (
              <Link key={b.id} href={qs({ branch: b.id })} className={cn("rounded-lg px-3 py-1.5 text-sm font-semibold", branch === b.id ? "bg-surface shadow-sm" : "text-muted")}>{b.name}</Link>
            ))}
          </div>
        )}
        {ctx.subscription.plan.features?.csv_export && (
          <a className={buttonVariants({ variant: "outline", size: "sm" })} href={`/api/analytics/export${qs({})}`}><Download className="h-4 w-4" />{d.common.exportCsv}</a>
        )}
      </div>

      {!a || a.totals.customers === 0 ? (
        <Card><CardBody><p className="py-10 text-center text-muted">{d.analytics.noData}</p></CardBody></Card>
      ) : (
        <>
          <div className="grid grid-cols-2 gap-3 md:grid-cols-5">
            <Stat label={d.analytics.customers} value={a.totals.customers} sub={`${d.analytics.completed}: ${a.totals.completed}`} />
            <Stat label={d.analytics.avgWait} value={a.totals.avg_wait_minutes == null ? "–" : `${a.totals.avg_wait_minutes} ${d.common.min}`} />
            <Stat label={d.analytics.avgResponse} value={a.totals.avg_response_seconds == null ? "–" : `${a.totals.avg_response_seconds} ${d.common.sec}`} />
            <Stat label={d.analytics.noShowRate} value={pct(a.totals.no_show_rate)} />
            <Stat label={d.analytics.cancelRate} value={pct(a.totals.cancellation_rate)} />
          </div>
          <div className="grid gap-4 lg:grid-cols-2">
            <Card><CardHeader title={d.analytics.daily} /><CardBody><BarChart data={daily} label={d.analytics.daily} valueLabel={d.analytics.customers} /></CardBody></Card>
            <Card><CardHeader title={d.analytics.peak} /><CardBody><BarChart data={hourly} label={d.analytics.peak} valueLabel={d.analytics.customers} /></CardBody></Card>
          </div>
          <Card>
            <CardHeader title={d.analytics.branchCompare} />
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead className="text-muted"><tr>
                  <th className="px-5 py-2 text-start">{d.common.branch}</th>
                  <th className="px-5 py-2 text-end">{d.analytics.customers}</th>
                  <th className="px-5 py-2 text-end">{d.analytics.avgWait}</th>
                  <th className="px-5 py-2 text-end">{d.analytics.avgResponse}</th>
                  <th className="px-5 py-2 text-end">{d.analytics.noShowRate}</th>
                </tr></thead>
                <tbody className="divide-y divide-border tabular">
                  {a.branches.map((b) => (
                    <tr key={b.branch_id}>
                      <td className="px-5 py-2 font-medium">{b.branch_name}</td>
                      <td className="px-5 py-2 text-end">{b.customers}</td>
                      <td className="px-5 py-2 text-end">{b.avg_wait_minutes ?? "–"} {d.common.min}</td>
                      <td className="px-5 py-2 text-end">{b.avg_response_seconds ?? "–"} {d.common.sec}</td>
                      <td className="px-5 py-2 text-end">{pct(b.no_show_rate)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Card>
        </>
      )}
    </div>
  );
}
