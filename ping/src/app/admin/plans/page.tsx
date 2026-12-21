import { createUserClient } from "@/lib/supabase/server";
import { getDict } from "@/lib/i18n/server";
import type { Plan } from "@/lib/types";
import { Card, CardBody, CardHeader } from "@/components/ui/card";
import { Field, Input } from "@/components/ui/input";
import { Switch } from "@/components/ui/switch";
import { ActionForm } from "@/components/admin-forms";
import { upsertPlan } from "../actions";

const FEATURES = ["analytics", "csv_export", "sms", "whatsapp", "custom_branding", "web_push"] as const;

async function PlanForm({ plan }: { plan?: Plan }) {
  const d = await getDict();
  return (
    <ActionForm action={upsertPlan} submit={d.common.save} className="grid gap-3 sm:grid-cols-4">
      <Field label={d.admin.code} htmlFor={`code-${plan?.id}`}><Input id={`code-${plan?.id}`} name="code" defaultValue={plan?.code} readOnly={!!plan} required dir="ltr" /></Field>
      <Field label={d.admin.nameEn} htmlFor={`ne-${plan?.id}`}><Input id={`ne-${plan?.id}`} name="name_en" defaultValue={plan?.name_en} required /></Field>
      <Field label={d.admin.nameAr} htmlFor={`na-${plan?.id}`}><Input id={`na-${plan?.id}`} name="name_ar" defaultValue={plan?.name_ar} required dir="rtl" /></Field>
      <Field label={d.admin.currency} htmlFor={`cur-${plan?.id}`}><Input id={`cur-${plan?.id}`} name="currency" defaultValue={plan?.currency ?? "SAR"} maxLength={3} /></Field>
      <Field label={d.admin.priceMonthly} htmlFor={`pm-${plan?.id}`}><Input id={`pm-${plan?.id}`} name="price_monthly_minor" type="number" min={0} defaultValue={plan?.price_monthly_minor ?? ""} /></Field>
      <Field label={d.admin.priceAnnual} htmlFor={`pa-${plan?.id}`}><Input id={`pa-${plan?.id}`} name="price_annual_minor" type="number" min={0} defaultValue={plan?.price_annual_minor ?? ""} /></Field>
      <Field label={d.admin.trialDays} htmlFor={`td-${plan?.id}`}><Input id={`td-${plan?.id}`} name="trial_days" type="number" min={0} max={365} defaultValue={plan?.trial_days ?? 14} /></Field>
      <Field label={d.admin.sortOrder} htmlFor={`so-${plan?.id}`}><Input id={`so-${plan?.id}`} name="sort_order" type="number" defaultValue={plan?.sort_order ?? 0} /></Field>
      <Field label={d.admin.maxBranches} htmlFor={`mb-${plan?.id}`}><Input id={`mb-${plan?.id}`} name="max_branches" type="number" min={1} defaultValue={plan?.max_branches ?? 1} /></Field>
      <Field label={d.admin.maxStaff} htmlFor={`ms-${plan?.id}`}><Input id={`ms-${plan?.id}`} name="max_staff" type="number" min={1} defaultValue={plan?.max_staff ?? 3} /></Field>
      <div className="sm:col-span-2"><Field label={d.admin.messageLimit} htmlFor={`ml-${plan?.id}`}><Input id={`ml-${plan?.id}`} name="monthly_notification_limit" type="number" min={0} defaultValue={plan?.monthly_notification_limit ?? ""} /></Field></div>
      <fieldset className="sm:col-span-4">
        <legend className="mb-1 text-sm font-medium">{d.admin.features}</legend>
        <div className="grid gap-x-6 sm:grid-cols-3">
          {FEATURES.map((f) => <Switch key={f} name={`f_${f}`} defaultChecked={plan ? !!plan.features?.[f] : true} label={d.billing.features[f]} />)}
          <Switch name="is_active" defaultChecked={plan?.is_active ?? true} label={d.common.active} />
          <Switch name="is_public" defaultChecked={plan?.is_public ?? true} label={d.admin.isPublic} />
        </div>
      </fieldset>
    </ActionForm>
  );
}

export default async function PlansPage() {
  const d = await getDict();
  const supabase = await createUserClient();
  const { data } = await supabase.from("subscription_plans").select("*").order("sort_order");
  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-extrabold">{d.admin.plans}</h1>
      {((data ?? []) as Plan[]).map((p) => (
        <Card key={p.id}><CardHeader title={`${p.name_en} · ${p.name_ar}`} description={p.code} /><CardBody><PlanForm plan={p} /></CardBody></Card>
      ))}
      <Card><CardHeader title={d.admin.newPlan} /><CardBody><PlanForm /></CardBody></Card>
    </div>
  );
}
