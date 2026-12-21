import { requireOwner } from "@/lib/auth";
import { createUserClient } from "@/lib/supabase/server";
import { DEFAULT_TEMPLATES } from "@/lib/notifications/templates";
import { BusinessForms } from "./forms";

export const metadata = { title: "Business" };

export default async function BusinessPage() {
  const ctx = await requireOwner();
  const supabase = await createUserClient();
  const { data: tpls } = await supabase.from("notification_templates").select("template_key, locale, body").eq("organization_id", ctx.org.id);
  const templates: Record<string, string> = {};
  for (const t of tpls ?? []) templates[`${t.template_key}_${t.locale}`] = t.body;
  return <BusinessForms org={ctx.org} templates={templates} defaults={DEFAULT_TEMPLATES} branding={!!ctx.subscription.plan.features?.custom_branding} />;
}
