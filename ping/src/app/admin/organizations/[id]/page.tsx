import { notFound } from "next/navigation";
import { createUserClient } from "@/lib/supabase/server";
import { getDict } from "@/lib/i18n/server";
import { Card, CardBody, CardHeader, Badge } from "@/components/ui/card";
import { Field, Input, Select } from "@/components/ui/input";
import { ActionForm, StatusToggle } from "@/components/admin-forms";
import { setOrgStatus, updateSubscription, recordPayment } from "../../actions";

const local = (iso: string | null) => (iso ? new Date(iso).toISOString().slice(0, 16) : "");

export default async function OrgDetail({ params }: PageProps<"/admin/organizations/[id]">) {
  const { id } = await params;
  const d = await getDict();
  const supabase = await createUserClient();
  const [{ data: org }, { data: sub }, { data: state }, { data: plans }, { data: audit }, { data: bills }, { data: branches }] = await Promise.all([
    supabase.from("organizations").select("*").eq("id", id).maybeSingle(),
    supabase.from("subscriptions").select("*, subscription_plans(code)").eq("organization_id", id).maybeSingle(),
    supabase.rpc("subscription_state", { p_org: id }),
    supabase.from("subscription_plans").select("code, name_en").order("sort_order"),
    supabase.from("audit_logs").select("id, action, target_type, created_at, data").eq("organization_id", id).order("created_at", { ascending: false }).limit(30),
    supabase.from("billing_records").select("*").eq("organization_id", id).order("issued_at", { ascending: false }).limit(20),
    supabase.from("branches").select("id, name, is_active").eq("organization_id", id),
  ]);
  if (!org) notFound();
  const planCode = (sub?.subscription_plans as unknown as { code: string } | null)?.code;
  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center gap-3">
        <h1 className="text-2xl font-extrabold">{org.name}</h1>
        <Badge className={org.status === "suspended" ? "bg-st-no-show/12 text-st-no-show" : "bg-st-arrived/12 text-st-arrived"}>{(d.billing.states as Record<string, string>)[org.status === "suspended" ? "suspended" : (state as string)]}</Badge>
        <span className="text-sm text-muted" dir="ltr">{org.slug} · {org.contact_email}</span>
        <div className="ms-auto"><StatusToggle orgId={id} status={org.status} run={setOrgStatus} /></div>
      </div>
      {org.suspended_reason && <p className="rounded-xl bg-st-no-show/10 p-3 text-sm text-st-no-show">{org.suspended_reason}</p>}

      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader title={d.admin.updateSubscription} />
          <CardBody>
            <ActionForm action={updateSubscription} submit={d.common.save}>
              <input type="hidden" name="orgId" value={id} />
              <Field label={d.admin.plan} htmlFor="plan"><Select id="plan" name="plan" defaultValue={planCode}>{(plans ?? []).map((p) => <option key={p.code} value={p.code}>{p.name_en}</option>)}</Select></Field>
              <Field label={d.common.status} htmlFor="status"><Select id="status" name="status" defaultValue={sub?.status}>{["trialing", "active", "past_due", "canceled", "expired"].map((s) => <option key={s} value={s}>{s}</option>)}</Select></Field>
              <Field label={d.billing.interval} htmlFor="interval"><Select id="interval" name="interval" defaultValue={sub?.billing_interval}><option value="monthly">{d.billing.monthly}</option><option value="annual">{d.billing.annual}</option></Select></Field>
              <Field label={d.admin.trialEnds} htmlFor="trialEnds"><Input id="trialEnds" name="trialEnds" type="datetime-local" defaultValue={local(sub?.trial_ends_at)} /></Field>
              <Field label={d.admin.periodEnd} htmlFor="periodEnd"><Input id="periodEnd" name="periodEnd" type="datetime-local" defaultValue={local(sub?.current_period_end)} /></Field>
              <Field label={d.admin.graceEnds} htmlFor="graceEnds"><Input id="graceEnds" name="graceEnds" type="datetime-local" defaultValue={local(sub?.grace_period_ends_at)} /></Field>
            </ActionForm>
          </CardBody>
        </Card>
        <Card>
          <CardHeader title={d.admin.recordPayment} />
          <CardBody>
            <ActionForm action={recordPayment} submit={d.admin.recordPayment}>
              <input type="hidden" name="orgId" value={id} />
              <Field label={d.admin.amountMinor} htmlFor="amount"><Input id="amount" name="amount" type="number" min={0} required /></Field>
              <Field label={d.admin.currency} htmlFor="currency"><Input id="currency" name="currency" defaultValue="SAR" maxLength={3} /></Field>
              <Field label={d.billing.interval} htmlFor="pinterval"><Select id="pinterval" name="interval"><option value="monthly">{d.billing.monthly}</option><option value="annual">{d.billing.annual}</option></Select></Field>
              <Field label={d.admin.reference} htmlFor="reference"><Input id="reference" name="reference" maxLength={120} /></Field>
              <div className="sm:col-span-2"><Field label={d.admin.note} htmlFor="note"><Input id="note" name="note" maxLength={300} /></Field></div>
            </ActionForm>
          </CardBody>
        </Card>
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader title={d.billing.history} />
          <CardBody className="space-y-1 text-sm">
            {(bills ?? []).length === 0 && <p className="text-muted">{d.billing.noHistory}</p>}
            {(bills ?? []).map((b) => <div key={b.id} className="flex justify-between"><span>{b.issued_at.slice(0, 10)} · {b.provider_ref ?? "—"}</span><span className="tabular">{(b.amount_minor / 100).toFixed(2)} {b.currency}</span></div>)}
          </CardBody>
        </Card>
        <Card>
          <CardHeader title={d.admin.audit} description={`${d.common.branches}: ${(branches ?? []).map((b) => b.name).join(", ")}`} />
          <CardBody className="max-h-80 space-y-1 overflow-auto text-xs">
            {(audit ?? []).map((a) => <div key={a.id} className="flex gap-3"><span className="w-32 shrink-0 text-muted tabular">{a.created_at.slice(0, 16).replace("T", " ")}</span><span className="font-medium">{a.action}</span></div>)}
          </CardBody>
        </Card>
      </div>
    </div>
  );
}
