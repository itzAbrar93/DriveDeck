import Link from "next/link";
import { createUserClient } from "@/lib/supabase/server";
import { getDict } from "@/lib/i18n/server";
import { Card, CardBody, CardHeader, Badge } from "@/components/ui/card";
import { Field, Input, Select } from "@/components/ui/input";
import { ActionForm } from "@/components/admin-forms";
import { createOrg } from "../actions";

interface OrgRow { id: string; name: string; slug: string; status: string; subscription_state: string; plan_code: string | null; branches: number; staff: number; sessions_30d: number; created_at: string }

export default async function OrgsPage({ searchParams }: PageProps<"/admin/organizations">) {
  const d = await getDict();
  const q = (await searchParams).q;
  const supabase = await createUserClient();
  const [{ data }, { data: plans }] = await Promise.all([
    supabase.rpc("admin_list_organizations", { p_search: typeof q === "string" && q ? q.slice(0, 80) : null }),
    supabase.from("subscription_plans").select("code, name_en").order("sort_order"),
  ]);
  const rows = (data ?? []) as OrgRow[];
  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center gap-3">
        <h1 className="me-auto text-2xl font-extrabold">{d.admin.organizations}</h1>
        <form><Input name="q" defaultValue={typeof q === "string" ? q : ""} placeholder={d.common.search} className="w-64" /></form>
      </div>
      <Card>
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead className="text-muted"><tr>
              <th className="px-4 py-2 text-start">{d.common.name}</th><th className="px-4 py-2 text-start">{d.admin.plan}</th><th className="px-4 py-2 text-start">{d.common.status}</th>
              <th className="px-4 py-2 text-end">{d.common.branches}</th><th className="px-4 py-2 text-end">{d.nav.staff}</th><th className="px-4 py-2 text-end">{d.admin.sessions30d}</th>
            </tr></thead>
            <tbody className="divide-y divide-border">
              {rows.map((o) => (
                <tr key={o.id} className="hover:bg-surface-2">
                  <td className="px-4 py-2"><Link className="font-semibold hover:underline" href={`/admin/organizations/${o.id}`}>{o.name}</Link><div className="text-xs text-muted" dir="ltr">{o.slug}</div></td>
                  <td className="px-4 py-2">{o.plan_code}</td>
                  <td className="px-4 py-2">
                    <Badge className={o.status === "suspended" || o.subscription_state === "expired" ? "bg-st-no-show/12 text-st-no-show" : "bg-st-arrived/12 text-st-arrived"}>{(d.billing.states as Record<string, string>)[o.status === "suspended" ? "suspended" : o.subscription_state]}</Badge>
                  </td>
                  <td className="px-4 py-2 text-end tabular">{o.branches}</td><td className="px-4 py-2 text-end tabular">{o.staff}</td><td className="px-4 py-2 text-end tabular">{o.sessions_30d}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>
      <Card>
        <CardHeader title={d.admin.createOrg} />
        <CardBody>
          <ActionForm action={createOrg} submit={d.common.create}>
            <Field label={d.onboarding.businessName} htmlFor="name"><Input id="name" name="name" required /></Field>
            <Field label={d.onboarding.slug} htmlFor="slug"><Input id="slug" name="slug" required dir="ltr" /></Field>
            <Field label={d.admin.ownerEmail} htmlFor="email"><Input id="email" name="email" type="email" required dir="ltr" /></Field>
            <Field label={d.admin.ownerPassword} hint={d.staff.existingUser} htmlFor="password"><Input id="password" name="password" dir="ltr" minLength={8} /></Field>
            <Field label={d.admin.plan} htmlFor="plan"><Select id="plan" name="plan">{(plans ?? []).map((p) => <option key={p.code} value={p.code}>{p.name_en}</option>)}</Select></Field>
            <Field label={d.common.language} htmlFor="locale"><Select id="locale" name="locale"><option value="ar">العربية</option><option value="en">English</option></Select></Field>
          </ActionForm>
        </CardBody>
      </Card>
    </div>
  );
}
