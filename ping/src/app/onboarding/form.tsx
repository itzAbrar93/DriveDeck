"use client";
import { useActionState, useState } from "react";
import { createOrganization } from "./actions";
import { useDict } from "@/lib/i18n/client";
import { Button } from "@/components/ui/button";
import { Field, Input, Select } from "@/components/ui/input";

function slugify(s: string) {
  return s.toLowerCase().normalize("NFKD").replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "").slice(0, 48);
}

export function OnboardingForm() {
  const d = useDict();
  const [state, action, pending] = useActionState(createOrganization, null);
  const [slug, setSlug] = useState("");
  const [touched, setTouched] = useState(false);
  return (
    <form action={action} className="space-y-4">
      <Field label={d.onboarding.businessName} htmlFor="name">
        <Input id="name" name="name" required minLength={2} maxLength={120} onChange={(e) => !touched && setSlug(slugify(e.target.value))} />
      </Field>
      <Field label={d.onboarding.slug} hint={d.onboarding.slugHint} htmlFor="slug">
        <Input id="slug" name="slug" required dir="ltr" pattern="[a-z0-9][a-z0-9-]{1,46}[a-z0-9]" value={slug} onChange={(e) => { setTouched(true); setSlug(e.target.value.toLowerCase()); }} />
      </Field>
      <Field label={d.onboarding.branchName} htmlFor="branchName"><Input id="branchName" name="branchName" maxLength={120} /></Field>
      <Field label={d.onboarding.language} htmlFor="locale">
        <Select id="locale" name="locale" defaultValue={d.meta.locale}>
          <option value="ar">العربية</option>
          <option value="en">English</option>
        </Select>
      </Field>
      {state?.error && <p role="alert" className="rounded-xl bg-st-no-show/10 px-3 py-2 text-sm text-st-no-show">{(d.errors as Record<string, string>)[state.error] ?? d.errors.generic}</p>}
      <Button type="submit" size="lg" className="w-full" disabled={pending}>{d.onboarding.submit}</Button>
    </form>
  );
}
