import { getDict } from "@/lib/i18n/server";
import { checkHealth } from "@/lib/health";
import { Card, CardBody, CardHeader, Badge } from "@/components/ui/card";

export const dynamic = "force-dynamic";

export default async function HealthPage() {
  const d = await getDict();
  const h = await checkHealth();
  const ok = (v: boolean) => <Badge className={v ? "bg-st-arrived/12 text-st-arrived" : "bg-st-no-show/12 text-st-no-show"}>{v ? d.admin.ok : d.admin.down}</Badge>;
  const prov = (p: { provider: string; live: boolean } | null) => (p ? <span>{p.provider} {!p.live && <Badge className="bg-st-postponed/15 text-st-postponed">{d.common.devOnly}</Badge>}</span> : <span className="text-muted">{d.common.notConfigured}</span>);
  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-extrabold">{d.admin.health}</h1>
      <div className="grid gap-4 md:grid-cols-2">
        <Card><CardHeader title={d.admin.database} action={ok(h.database.ok)} /><CardBody className="space-y-1 text-sm">
          <div>{d.admin.latency}: <span className="tabular">{h.database.latencyMs} ms</span></div>
          <div className="text-muted">PostgreSQL {h.database.info?.version} · {Math.round((h.database.info?.db_size_bytes ?? 0) / 1048576)} MB</div>
        </CardBody></Card>
        <Card><CardHeader title={d.admin.realtime} action={ok(h.realtime.ok)} /><CardBody className="text-sm text-muted">Supabase Realtime</CardBody></Card>
        <Card><CardHeader title={d.admin.providers} /><CardBody className="space-y-2 text-sm">
          <div className="flex justify-between"><span>SMS</span>{prov(h.providers.sms)}</div>
          <div className="flex justify-between"><span>WhatsApp</span>{prov(h.providers.whatsapp)}</div>
          <div className="flex justify-between"><span>Web Push</span>{h.providers.webPush ? <span>VAPID</span> : <span className="text-muted">{d.common.notConfigured}</span>}</div>
        </CardBody></Card>
        <Card><CardHeader title={d.admin.jobs} /><CardBody className="space-y-2 text-sm">
          {h.database.info?.jobs ? h.database.info.jobs.map((j) => (
            <div key={j.name} className="flex justify-between gap-3"><span dir="ltr">{j.name} <span className="text-muted">({j.schedule})</span></span><span className="text-muted">{j.last_status ?? "—"} {j.last_run?.slice(11, 19)}</span></div>
          )) : <span className="text-muted">pg_cron {d.common.notConfigured}</span>}
        </CardBody></Card>
      </div>
    </div>
  );
}
