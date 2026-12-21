import { requireOwner } from "@/lib/auth";
import { createUserClient } from "@/lib/supabase/server";
import { getDict } from "@/lib/i18n/server";
import type { Plan } from "@/lib/types";
import { Card, CardBody, CardHeader, Badge } from "@/components/ui/card";
import { activePaymentProvider } from "@/lib/payments/provider";

export const metadata = { title: "Subscription" };

function money(minor: number | null, currency: string, locale: string) {
  if (minor == null) return "—";
  return new Intl.NumberFormat(locale === "ar" ? "ar-SA-u-nu-latn" : "en-SA", { style: "currency", currency }).format(minor / 100);
}
function date(iso: string | null, locale: string) {
  return iso ? new Date(iso).toLocaleDateString(locale === "ar" ? "ar-SA-u-nu-latn-ca-gregory" : "en-GB", { dateStyle: "medium" }) : "—";
}

export default async function BillingPage() {
  const ctx = await requireOwner();
  const d = await getDict();
  const L = d.meta.locale;
  const supabase = await createUserClient();
  const [{ data: usage }, { data: plans }, { data: records }] = await Promise.all([
    supabase.rpc("notification_usage", { p_org: ctx.org.id }),
    supabase.from("subscription_plans").select("*").eq("is_active", true).eq("is_public", true).order("sort_order"),
    supabase.from("billing_records").select("*").eq("organization_id", ctx.org.id).order("issued_at", { ascending: false }).limit(50),
  ]);
  const s = ctx.subscription;
  const p = s.plan;
  const u = usage as { used: number; limit: number | null } | null;
  const staffCount = (await supabase.from("organization_memberships").select("id", { count: "exact", head: true }).eq("organization_id", ctx.org.id).eq("is_active", true)).count ?? 0;
  const provider = activePaymentProvider();

  const meter = (label: string, used: number, max: number | null) => (
    <div>
      <div className="flex justify-between text-sm"><span>{label}</span><span className="tabular text-muted">{used} / {max ?? d.common.unlimited}</span></div>
      <div className="mt-1.5 h-2 overflow-hidden rounded-full bg-surface-2"><div className="h-full rounded-full bg-signal" style={{ width: `${max ? Math.min(100, (used / max) * 100) : 4}%` }} /></div>
    </div>
  );

  return (
    <div className="mx-auto max-w-4xl space-y-6 p-4 lg:p-8">
      <h1 className="text-2xl font-extrabold">{d.billing.title}</h1>
      <Card>
        <CardHeader title={d.billing.currentPlan} />
        <CardBody className="grid gap-6 sm:grid-cols-2">
          <dl className="space-y-3 text-sm">
            <div className="flex justify-between"><dt className="text-muted">{d.billing.currentPlan}</dt><dd className="font-semibold">{L === "ar" ? p.name_ar : p.name_en}</dd></div>
            <div className="flex justify-between"><dt className="text-muted">{d.billing.state}</dt><dd><Badge className={s.state === "expired" || s.state === "suspended" ? "bg-st-no-show/12 text-st-no-show" : s.state === "grace" || s.state === "past_due" ? "bg-st-postponed/15 text-st-postponed" : "bg-st-arrived/12 text-st-arrived"}>{d.billing.states[s.state]}</Badge></dd></div>
            {s.state === "trialing" && <div className="flex justify-between"><dt className="text-muted">{d.billing.trialEnds}</dt><dd>{date(s.trial_ends_at, L)}</dd></div>}
            {s.state !== "trialing" && <div className="flex justify-between"><dt className="text-muted">{d.billing.periodEnds}</dt><dd>{date(s.current_period_end, L)}</dd></div>}
            <div className="flex justify-between"><dt className="text-muted">{d.billing.interval}</dt><dd>{s.billing_interval === "annual" ? d.billing.annual : d.billing.monthly}</dd></div>
          </dl>
          <div className="space-y-4">
            <h3 className="text-sm font-semibold">{d.billing.usage}</h3>
            {meter(d.common.branches, ctx.branches.filter((b) => b.is_active).length, p.max_branches)}
            {meter(d.nav.staff, staffCount, p.max_staff)}
            {meter(d.billing.messagesThisMonth, u?.used ?? 0, u?.limit ?? null)}
          </div>
          <div className="flex flex-wrap gap-2 sm:col-span-2">
            {Object.entries(d.billing.features).map(([k, label]) => (
              <Badge key={k} className={p.features?.[k] ? "bg-st-arrived/12 text-st-arrived" : "bg-surface-2 text-muted line-through"}>{label}</Badge>
            ))}
          </div>
        </CardBody>
      </Card>

      <Card>
        <CardHeader title={d.billing.plans} description={provider.online ? undefined : d.billing.upgradeHint} />
        <CardBody className="grid gap-3 sm:grid-cols-3">
          {((plans ?? []) as Plan[]).map((pl) => (
            <div key={pl.id} className={`rounded-xl border p-4 ${pl.id === p.id ? "border-signal" : "border-border"}`}>
              <div className="font-semibold">{L === "ar" ? pl.name_ar : pl.name_en}</div>
              <div className="mt-1 text-sm text-muted">{money(pl.price_monthly_minor, pl.currency, L)} {pl.price_monthly_minor != null && d.landing.perMonth}</div>
              <div className="text-sm text-muted">{money(pl.price_annual_minor, pl.currency, L)} {pl.price_annual_minor != null && d.landing.perYear}</div>
              <div className="mt-2 text-xs text-muted">{pl.max_branches} {d.common.branches} · {pl.max_staff} {d.nav.staff}</div>
            </div>
          ))}
        </CardBody>
      </Card>

      <Card>
        <CardHeader title={d.billing.history} />
        {(records ?? []).length === 0 ? (
          <CardBody><p className="text-sm text-muted">{d.billing.noHistory}</p></CardBody>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="text-start text-muted"><tr><th className="px-5 py-2 text-start">{d.billing.date}</th><th className="px-5 py-2 text-start">{d.billing.amount}</th><th className="px-5 py-2 text-start">{d.billing.period}</th><th className="px-5 py-2 text-start">{d.common.status}</th><th className="px-5 py-2 text-start">{d.billing.reference}</th></tr></thead>
              <tbody className="divide-y divide-border">
                {(records ?? []).map((r) => (
                  <tr key={r.id}><td className="px-5 py-2">{date(r.issued_at, L)}</td><td className="px-5 py-2 tabular">{money(r.amount_minor, r.currency, L)}</td><td className="px-5 py-2">{date(r.period_start, L)} – {date(r.period_end, L)}</td><td className="px-5 py-2">{r.status}</td><td className="px-5 py-2" dir="ltr">{r.provider_ref ?? "—"}</td></tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </div>
  );
}
