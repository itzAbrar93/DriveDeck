import Link from "next/link";
import { BellRing, Building2, Languages, MessageSquare, QrCode, ShieldCheck, Smartphone, TimerReset, Users } from "lucide-react";
import { getDict } from "@/lib/i18n/server";
import { fmt } from "@/lib/i18n/config";
import { createServiceClient } from "@/lib/supabase/server";
import type { Plan } from "@/lib/types";
import { PingLogo, PingSymbol } from "@/components/brand/logo";
import { LanguageToggle, ThemeToggle } from "@/components/preferences";
import { buttonVariants } from "@/components/ui/button";

export const dynamic = "force-dynamic";

function money(minor: number, currency: string, locale: string) {
  return new Intl.NumberFormat(locale === "ar" ? "ar-SA-u-nu-latn" : "en-SA", { style: "currency", currency, maximumFractionDigits: 0 }).format(minor / 100);
}

export default async function Landing() {
  const d = await getDict();
  const locale = d.meta.locale;
  let plans: Plan[] = [];
  try {
    const { data } = await createServiceClient().from("subscription_plans").select("*").eq("is_active", true).eq("is_public", true).order("sort_order");
    plans = (data ?? []) as Plan[];
  } catch {
    plans = [];
  }
  const features = [
    { icon: Zap2, text: d.landing.f1 },
    { icon: BellRing, text: d.landing.f2 },
    { icon: MessageSquare, text: d.landing.f3 },
    { icon: Building2, text: d.landing.f4 },
    { icon: TimerReset, text: d.landing.f5 },
    { icon: Languages, text: d.landing.f6 },
  ];
  return (
    <div className="flex min-h-dvh flex-col">
      <header className="mx-auto flex w-full max-w-6xl items-center justify-between px-5 py-4">
        <PingLogo size={30} />
        <nav className="flex items-center gap-1">
          <LanguageToggle />
          <ThemeToggle />
          <Link href="/login" className={buttonVariants({ variant: "ghost", size: "sm" })}>{d.landing.navSignIn}</Link>
          <Link href="/signup" className={buttonVariants({ size: "sm" })}>{d.landing.navStart}</Link>
        </nav>
      </header>

      <main className="flex-1">
        <section className="mx-auto grid w-full max-w-6xl items-center gap-10 px-5 py-12 md:grid-cols-[1.2fr_1fr] md:py-20">
          <div>
            <p className="inline-flex items-center gap-2 rounded-full border border-border px-3 py-1 text-sm font-semibold"><span className="h-2 w-2 rounded-full bg-signal" />{d.common.tagline}</p>
            <h1 className="mt-5 text-4xl font-extrabold leading-[1.1] tracking-tight md:text-6xl">{d.landing.heroTitle}</h1>
            <p className="mt-5 max-w-xl text-lg text-muted">{d.landing.heroBody}</p>
            <div className="mt-8 flex flex-wrap gap-3">
              <Link href="/signup" className={buttonVariants({ size: "xl" })}>{d.landing.ctaStart}</Link>
              <a href="#how" className={buttonVariants({ size: "xl", variant: "outline" })}>{d.landing.ctaDemo}</a>
            </div>
          </div>
          {/* Phone mock: the buzzer screen */}
          <div className="mx-auto w-full max-w-[300px]">
            <div className="rounded-[44px] border-[10px] border-fg bg-signal p-6 text-signal-ink shadow-2xl">
              <div className="text-center text-xs font-semibold opacity-70">Café · Olaya</div>
              <div className="relative mx-auto my-8 grid h-32 w-32 place-items-center">
                <span className="ping-ripple absolute inset-0 rounded-full border-[5px] border-signal-ink/40" />
                <span className="ping-ripple ping-ripple-delay absolute inset-0 rounded-full border-[5px] border-signal-ink/30" />
                <PingSymbol width={88} height={88} />
              </div>
              <div className="text-center text-2xl font-extrabold">{d.buzzer.notifiedTitle}</div>
              <div className="ticket mt-3 text-center text-6xl" dir="ltr">A-042</div>
              <div className="mt-6 rounded-2xl bg-fg py-3 text-center font-bold text-bg">{d.buzzer.imComing}</div>
              <div className="mt-2 rounded-2xl border-2 border-signal-ink/30 py-2.5 text-center text-sm font-semibold">{d.buzzer.moreTime}</div>
            </div>
          </div>
        </section>

        <section id="how" className="border-y border-border bg-surface">
          <div className="mx-auto max-w-6xl px-5 py-16">
            <h2 className="text-3xl font-extrabold">{d.landing.howTitle}</h2>
            <div className="mt-8 grid gap-6 md:grid-cols-3">
              {[
                { icon: QrCode, t: d.landing.how1Title, b: d.landing.how1Body },
                { icon: Smartphone, t: d.landing.how2Title, b: d.landing.how2Body },
                { icon: BellRing, t: d.landing.how3Title, b: d.landing.how3Body },
              ].map((s, i) => (
                <div key={i} className="rounded-2xl border border-border p-6">
                  <div className="flex items-center gap-3"><span className="grid h-10 w-10 place-items-center rounded-xl bg-signal text-signal-ink"><s.icon className="h-5 w-5" /></span><span className="text-sm font-bold text-muted">0{i + 1}</span></div>
                  <h3 className="mt-4 text-xl font-bold">{s.t}</h3>
                  <p className="mt-2 text-muted">{s.b}</p>
                </div>
              ))}
            </div>
          </div>
        </section>

        <section className="mx-auto max-w-6xl px-5 py-16">
          <h2 className="text-3xl font-extrabold">{d.landing.featuresTitle}</h2>
          <ul className="mt-8 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {features.map((f, i) => (
              <li key={i} className="flex items-start gap-3 rounded-2xl bg-surface-2 p-5"><f.icon className="mt-0.5 h-5 w-5 shrink-0 text-signal-text" /><span className="font-medium">{f.text}</span></li>
            ))}
          </ul>
          <p className="mt-10 text-center text-muted"><span className="font-semibold text-fg">{d.landing.forTitle}:</span> {d.landing.forList}</p>
        </section>

        {plans.length > 0 && (
          <section className="border-t border-border bg-surface">
            <div className="mx-auto max-w-6xl px-5 py-16">
              <h2 className="text-3xl font-extrabold">{d.landing.pricingTitle}</h2>
              <p className="mt-2 text-muted">{d.landing.pricingNote}</p>
              <div className="mt-8 grid gap-4 md:grid-cols-3">
                {plans.map((p) => (
                  <div key={p.id} className="flex flex-col rounded-2xl border border-border p-6">
                    <h3 className="text-xl font-bold">{locale === "ar" ? p.name_ar : p.name_en}</h3>
                    <div className="mt-3 text-2xl font-extrabold">
                      {p.price_monthly_minor != null ? <>{money(p.price_monthly_minor, p.currency, locale)} <span className="text-sm font-medium text-muted">{d.landing.perMonth}</span></> : d.landing.contactSales}
                    </div>
                    {p.price_annual_minor != null && <div className="text-sm text-muted">{money(p.price_annual_minor, p.currency, locale)} {d.landing.perYear}</div>}
                    <ul className="mt-5 space-y-2 text-sm">
                      <li className="flex gap-2"><Building2 className="h-4 w-4 text-muted" />{fmt(d.landing.planBranches, { n: p.max_branches })}</li>
                      <li className="flex gap-2"><Users className="h-4 w-4 text-muted" />{fmt(d.landing.planStaff, { n: p.max_staff })}</li>
                      <li className="flex gap-2"><MessageSquare className="h-4 w-4 text-muted" />{p.monthly_notification_limit == null ? d.landing.planMessagesUnlimited : fmt(d.landing.planMessages, { n: p.monthly_notification_limit })}</li>
                      <li className="flex gap-2"><ShieldCheck className="h-4 w-4 text-muted" />{fmt(d.landing.trialDays, { n: p.trial_days })}</li>
                    </ul>
                    <div className="flex-1" />
                    <Link href="/signup" className={buttonVariants({ variant: "outline", className: "mt-6" })}>{d.landing.navStart}</Link>
                  </div>
                ))}
              </div>
            </div>
          </section>
        )}
      </main>

      <footer className="border-t border-border">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-3 px-5 py-6 text-sm text-muted">
          <span className="flex items-center gap-3"><PingSymbol width={20} height={20} /> {d.landing.footer}</span>
          <Link href="/privacy" className="hover:underline">{d.landing.privacy}</Link>
        </div>
      </footer>
    </div>
  );
}

function Zap2(props: React.SVGProps<SVGSVGElement>) {
  return <BellRing {...props} />;
}
