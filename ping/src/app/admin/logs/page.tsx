import { createUserClient } from "@/lib/supabase/server";
import { getDict } from "@/lib/i18n/server";
import { Card, CardHeader } from "@/components/ui/card";

export default async function LogsPage() {
  const d = await getDict();
  const supabase = await createUserClient();
  const [{ data: audit }, { data: errors }] = await Promise.all([
    supabase.from("audit_logs").select("id, organization_id, actor_user_id, action, target_type, target_id, data, created_at").order("created_at", { ascending: false }).limit(200),
    supabase.from("error_logs").select("id, level, source, message, context, created_at").order("created_at", { ascending: false }).limit(200),
  ]);
  const time = (iso: string) => iso.slice(0, 19).replace("T", " ");
  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-extrabold">{d.admin.logs}</h1>
      <Card>
        <CardHeader title={d.admin.errors} />
        <div className="max-h-[28rem] overflow-auto">
          <table className="w-full text-xs"><tbody className="divide-y divide-border">
            {(errors ?? []).length === 0 && <tr><td className="px-4 py-3 text-muted">—</td></tr>}
            {(errors ?? []).map((e) => (
              <tr key={e.id}><td className="whitespace-nowrap px-4 py-2 text-muted tabular">{time(e.created_at)}</td><td className="px-2 py-2 font-semibold">{e.level}</td><td className="px-2 py-2">{e.source}</td><td className="px-4 py-2"><div>{e.message}</div><code className="text-muted" dir="ltr">{JSON.stringify(e.context).slice(0, 300)}</code></td></tr>
            ))}
          </tbody></table>
        </div>
      </Card>
      <Card>
        <CardHeader title={d.admin.audit} />
        <div className="max-h-[36rem] overflow-auto">
          <table className="w-full text-xs">
            <thead className="text-muted"><tr><th className="px-4 py-2 text-start">{d.admin.when}</th><th className="px-2 py-2 text-start">{d.admin.action}</th><th className="px-2 py-2 text-start">{d.admin.target}</th><th className="px-4 py-2 text-start">{d.admin.actor}</th></tr></thead>
            <tbody className="divide-y divide-border">
              {(audit ?? []).map((a) => (
                <tr key={a.id}><td className="whitespace-nowrap px-4 py-2 text-muted tabular">{time(a.created_at)}</td><td className="px-2 py-2 font-medium">{a.action}</td><td className="px-2 py-2" dir="ltr">{a.target_type}:{String(a.target_id ?? "").slice(0, 8)}</td><td className="px-4 py-2 text-muted" dir="ltr">{String(a.actor_user_id ?? "system").slice(0, 8)}</td></tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>
    </div>
  );
}
