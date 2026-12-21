import type { Metadata } from "next";
import { cookies, headers } from "next/headers";
import { guestNonce, loadGuestView, type GuestView } from "@/lib/guest";
import { isLocale, LOCALE_COOKIE } from "@/lib/i18n/config";
import { I18nProvider } from "@/lib/i18n/client";
import { Buzzer } from "@/components/buzzer/buzzer";
import { BuzzerNotFound } from "@/components/buzzer/not-found";

export const metadata: Metadata = { title: "Your turn", robots: { index: false, follow: false }, referrer: "no-referrer" };

export default async function GuestPage({ params }: PageProps<"/s/[token]">) {
  const { token } = await params;
  const h = await headers();
  const ip = (h.get(process.env.TRUSTED_IP_HEADER || "x-forwarded-for") || "").split(",")[0]?.trim() || "unknown";
  let view: GuestView | null = null;
  try {
    view = await loadGuestView(await guestNonce(token, ip));
  } catch {
    view = null;
  }
  const cookieLocale = (await cookies()).get(LOCALE_COOKIE)?.value;
  const locale = isLocale(cookieLocale) ? cookieLocale : view?.organization.default_locale ?? "ar";
  return (
    <I18nProvider locale={locale}>
      <div dir={locale === "ar" ? "rtl" : "ltr"} lang={locale} className="flex min-h-dvh flex-col">
        {view ? <Buzzer token={token} initial={view} vapidKey={process.env.NEXT_PUBLIC_VAPID_PUBLIC_KEY || null} /> : <BuzzerNotFound />}
      </div>
    </I18nProvider>
  );
}
