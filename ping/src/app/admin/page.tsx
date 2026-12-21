import { createUserClient } from "@/lib/supabase/server";
import { getDict } from "@/lib/i18n/server";
import { Card, CardBody, CardHeader, Stat } from "@/components/ui/card";
import { BarChart } from "@/components/charts/bars";

export const metadata = { title: "Admin" };

export default async function AdminHome() {
  const d = await getDict();
  const supabase = await createUserClient();
  const { data } = await supabase.rpc("admin_platform_stats");
  const s = (data ?? {}) as Record<string, number> & { subscriptions: Record<string, number>; daily_sessions: { day: string; sessions: number }[] };
  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-extrabold">{d.admin.overview}</h1>
      <div className="grid grid-cols-2 gap-3 md:grid-cols-4">
        <Stat label={d.admin.totalOrgs} value={s.organizations ?? 0} sub={`${d.admin.activeOrgs}: ${s.organizations_active ?? 0} · ${d.admin.suspendedOrgs}: ${s.organizations_suspended ?? 0}`} />
        <Stat label={d.common.branches} value={s.branches ?? 0} sub={`${d.nav.staff}: ${s.staff ?? 0}`} />
        <Stat label={d.admin.sessions24h} value={s.sessions_today ?? 0} sub={`${d.admin.sessions30d}: ${s.sessions_30d ?? 0}`} />
        <Stat label={d.admin.pings24h} value={s.pings_today ?? 0} sub={`${d.admin.messages30d}: ${s.external_messages_30d ?? 0}`} />
      </div>
      <div className="grid gap-4 lg:grid-cols-[2fr_1fr]">
        <Card>
          <CardHeader title={d.admin.sessions30d} />
          <CardBody><BarChart data={(s.daily_sessions ?? []).map((x) => ({ key: x.day, label: x.day.slice(5), value: x.sessions }))} label={d.admin.sessions30d} valueLabel={d.admin.sessions30d} /></CardBody>
        </Card>
        <Card>
          <CardHeader title={d.admin.subscription} description={`${d.admin.errors24h}: ${s.errors_24h ?? 0}`} />
          <CardBody className="space-y-2 text-sm">
            {Object.entries(s.subscriptions ?? {}).map(([k, v]) => (
              <div key={k} className="flex justify-between"><span>{(d.billing.states as Record<string, string>)[k] ?? k}</span><span className="font-semibold tabular">{v}</span></div>
            ))}
          </CardBody>
        </Card>
      </div>
    </div>
  );
}
