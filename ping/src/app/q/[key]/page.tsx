import type { Metadata } from "next";
import { cookies } from "next/headers";
import { createServiceClient } from "@/lib/supabase/server";
import { isLocale, LOCALE_COOKIE } from "@/lib/i18n/config";
import { I18nProvider } from "@/lib/i18n/client";
import { RegisterForm, RegisterUnavailable } from "@/components/register/register-form";

export const metadata: Metadata = { title: "Join the queue", robots: { index: false } };

export default async function RegisterPage({ params, searchParams }: PageProps<"/q/[key]">) {
  const { key } = await params;
  const sp = await searchParams;
  const source = sp.src === "qr" ? "qr" : "link";
  const valid = /^[a-f0-9]{12,32}$/.test(key);
  const db = createServiceClient();
  const { data: b } = valid
    ? await db
        .from("branches")
        .select("id, name, organization_id, is_active, accepting_customers, self_registration_enabled, allow_anonymous, require_phone, ask_party_size, max_party_size, organizations(name, logo_url, brand_color, default_locale, data_retention_days, status)")
        .eq("public_key", key)
        .maybeSingle()
    : { data: null };

  const org = b?.organizations as unknown as { name: string; logo_url: string | null; brand_color: string | null; default_locale: "ar" | "en"; data_retention_days: number; status: string } | undefined;
  const cookieLocale = (await cookies()).get(LOCALE_COOKIE)?.value;
  const locale = isLocale(cookieLocale) ? cookieLocale : org?.default_locale ?? "ar";

  let state: "ok" | "paused" | "unavailable" = "unavailable";
  let waiting = 0;
  if (b && org && b.is_active && b.self_registration_enabled && org.status === "active") {
    const { data: sub } = await db.rpc("subscription_state", { p_org: b.organization_id });
    if (sub !== "expired" && sub !== "suspended") {
      state = b.accepting_customers ? "ok" : "paused";
      const { count } = await db.from("queue_sessions").select("id", { count: "exact", head: true }).eq("branch_id", b.id).eq("status", "waiting");
      waiting = count ?? 0;
    }
  }

  return (
    <I18nProvider locale={locale}>
      <div dir={locale === "ar" ? "rtl" : "ltr"} lang={locale} className="flex min-h-dvh flex-col">
        {state === "unavailable" || !b || !org ? (
          <RegisterUnavailable />
        ) : (
          <RegisterForm
            branchKey={key}
            source={source}
            paused={state === "paused"}
            waiting={waiting}
            branch={{ name: b.name, allowAnonymous: b.allow_anonymous, requirePhone: b.require_phone, askPartySize: b.ask_party_size, maxPartySize: b.max_party_size }}
            org={{ name: org.name, logoUrl: org.logo_url, brandColor: org.brand_color, retentionDays: org.data_retention_days }}
          />
        )}
      </div>
    </I18nProvider>
  );
}
