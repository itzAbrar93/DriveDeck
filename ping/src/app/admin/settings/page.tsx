import { createUserClient } from "@/lib/supabase/server";
import { getDict } from "@/lib/i18n/server";
import { Card, CardBody, CardHeader } from "@/components/ui/card";
import { Field, Input, Select } from "@/components/ui/input";
import { Switch } from "@/components/ui/switch";
import { ActionForm } from "@/components/admin-forms";
import { saveSettings } from "../actions";

export default async function SettingsPage() {
  const d = await getDict();
  const supabase = await createUserClient();
  const [{ data: rows }, { data: plans }] = await Promise.all([
    supabase.from("platform_settings").select("key, value"),
    supabase.from("subscription_plans").select("code, name_en").eq("is_active", true).order("sort_order"),
  ]);
  const s = Object.fromEntries((rows ?? []).map((r) => [r.key, r.value]));
  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-extrabold">{d.admin.settings}</h1>
      <Card>
        <CardHeader title={d.admin.settings} />
        <CardBody>
          <ActionForm action={saveSettings} submit={d.common.save}>
            <Field label={d.admin.defaultPlan} htmlFor="dp"><Select id="dp" name="default_plan_code" defaultValue={s.default_plan_code ?? "trial"}>{(plans ?? []).map((p) => <option key={p.code} value={p.code}>{p.name_en}</option>)}</Select></Field>
            <Field label={d.admin.graceDays} htmlFor="gd"><Input id="gd" name="grace_period_days" type="number" min={0} max={90} defaultValue={s.grace_period_days ?? 7} /></Field>
            <Field label={d.admin.regRate} htmlFor="rr"><Input id="rr" name="public_registration_rate_per_minute" type="number" min={1} max={1000} defaultValue={s.public_registration_rate_per_minute ?? 20} /></Field>
            <Field label={d.admin.maintenance} htmlFor="mb"><Input id="mb" name="maintenance_banner" defaultValue={s.maintenance_banner ?? ""} maxLength={300} /></Field>
            <div className="sm:col-span-2"><Switch name="self_signup_enabled" defaultChecked={s.self_signup_enabled ?? true} label={d.admin.selfSignup} /></div>
          </ActionForm>
        </CardBody>
      </Card>
    </div>
  );
}
