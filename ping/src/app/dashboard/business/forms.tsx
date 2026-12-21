"use client";
import { useActionState } from "react";
import { Upload } from "lucide-react";
import { updateProfile, uploadLogo, removeLogo, saveTemplates, type BizState } from "./actions";
import { useDict } from "@/lib/i18n/client";
import type { Organization } from "@/lib/types";
import { Card, CardBody, CardHeader } from "@/components/ui/card";
import { Field, Input, Select, Textarea } from "@/components/ui/input";
import { Button } from "@/components/ui/button";

function Status({ state }: { state: BizState }) {
  const d = useDict();
  if (state?.error) return <span role="alert" className="text-sm text-st-no-show">{(d.errors as Record<string, string>)[state.error] ?? d.errors.generic}</span>;
  if (state?.ok) return <span role="status" className="text-sm text-st-arrived">{d.common.saved}</span>;
  return null;
}

export function BusinessForms({ org, templates, defaults, branding }: {
  org: Organization; templates: Record<string, string>; defaults: Record<string, { ar: string; en: string }>; branding: boolean;
}) {
  const d = useDict();
  const [pState, pAction, pPending] = useActionState(updateProfile, null);
  const [lState, lAction, lPending] = useActionState(uploadLogo, null);
  const [tState, tAction, tPending] = useActionState(saveTemplates, null);

  return (
    <div className="mx-auto max-w-4xl space-y-6 p-4 lg:p-8">
      <h1 className="text-2xl font-extrabold">{d.business.title}</h1>

      <form action={pAction}>
        <Card>
          <CardHeader title={d.business.profile} />
          <CardBody className="grid gap-4 sm:grid-cols-2">
            <Field label={d.business.businessName} htmlFor="name"><Input id="name" name="name" defaultValue={org.name} required minLength={2} maxLength={120} /></Field>
            <Field label={d.business.defaultLanguage} htmlFor="default_locale">
              <Select id="default_locale" name="default_locale" defaultValue={org.default_locale}><option value="ar">العربية</option><option value="en">English</option></Select>
            </Field>
            <Field label={d.business.contactEmail} htmlFor="contact_email"><Input id="contact_email" name="contact_email" type="email" dir="ltr" defaultValue={org.contact_email ?? ""} /></Field>
            <Field label={d.business.contactPhone} htmlFor="contact_phone"><Input id="contact_phone" name="contact_phone" type="tel" dir="ltr" defaultValue={org.contact_phone ?? ""} /></Field>
            <Field label={d.business.brandColor} hint={branding ? undefined : d.business.brandingLocked} htmlFor="brand_color">
              <div className="flex items-center gap-2">
                <input id="brand_color_picker" type="color" defaultValue={org.brand_color ?? "#FF5A1F"} disabled={!branding} className="h-10 w-14 rounded-lg border border-border bg-surface" onChange={(e) => { (document.getElementById("brand_color") as HTMLInputElement).value = e.target.value; }} />
                <Input id="brand_color" name="brand_color" defaultValue={org.brand_color ?? ""} pattern="#[0-9a-fA-F]{6}" dir="ltr" disabled={!branding} placeholder="#FF5A1F" />
              </div>
            </Field>
            <Field label={d.business.retention} hint={d.business.retentionHint} htmlFor="data_retention_days"><Input id="data_retention_days" name="data_retention_days" type="number" min={1} max={3650} defaultValue={org.data_retention_days} /></Field>
            <div className="flex items-center gap-3 sm:col-span-2"><Button type="submit" disabled={pPending}>{d.common.save}</Button><Status state={pState} /></div>
          </CardBody>
        </Card>
      </form>

      <Card>
        <CardHeader title={d.business.branding} description={branding ? d.business.logoHint : d.business.brandingLocked} />
        <CardBody className="flex flex-wrap items-center gap-4">
          {org.logo_url ? (
            // eslint-disable-next-line @next/next/no-img-element
            <img src={org.logo_url} alt={d.business.logo} className="h-20 w-20 rounded-xl border border-border bg-white object-contain" />
          ) : (
            <div className="grid h-20 w-20 place-items-center rounded-xl bg-fg text-3xl font-bold text-bg">{org.name.slice(0, 1)}</div>
          )}
          <form action={lAction} className="flex flex-wrap items-center gap-2">
            <input name="logo" type="file" accept="image/png,image/jpeg,image/webp" required disabled={!branding} className="text-sm file:me-3 file:rounded-lg file:border-0 file:bg-surface-2 file:px-3 file:py-2 file:font-semibold" />
            <Button type="submit" variant="outline" disabled={lPending || !branding}><Upload className="h-4 w-4" />{d.business.uploadLogo}</Button>
            {org.logo_url && <Button type="button" variant="ghost" onClick={() => removeLogo()}>{d.business.removeLogo}</Button>}
            <Status state={lState} />
          </form>
        </CardBody>
      </Card>

      <form action={tAction}>
        <Card>
          <CardHeader title={d.business.templates} description={d.business.templatesHint} />
          <CardBody className="grid gap-4 sm:grid-cols-2">
            {(["waiting_link", "ping"] as const).map((key) =>
              (["ar", "en"] as const).map((loc) => (
                <Field key={`${key}_${loc}`} label={`${key === "ping" ? d.business.tplPing : d.business.tplWaitingLink} · ${loc === "ar" ? "العربية" : "English"}`} htmlFor={`${key}_${loc}`}>
                  <Textarea id={`${key}_${loc}`} name={`${key}_${loc}`} dir={loc === "ar" ? "rtl" : "ltr"} defaultValue={templates[`${key}_${loc}`] ?? ""} placeholder={defaults[key][loc]} maxLength={600} />
                </Field>
              )),
            )}
            <div className="flex items-center gap-3 sm:col-span-2"><Button type="submit" disabled={tPending}>{d.common.save}</Button><Status state={tState} /></div>
          </CardBody>
        </Card>
      </form>
    </div>
  );
}
