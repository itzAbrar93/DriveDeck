"use client";
import { useState } from "react";
import { useRouter } from "next/navigation";
import { Minus, Plus, Ticket } from "lucide-react";
import { useDict } from "@/lib/i18n/client";
import { fmt } from "@/lib/i18n/config";
import { Button } from "@/components/ui/button";
import { Field, Input } from "@/components/ui/input";
import { PingLogo } from "@/components/brand/logo";
import { LanguageToggle } from "@/components/preferences";

export function RegisterUnavailable() {
  const d = useDict();
  return (
    <main className="mx-auto flex w-full max-w-md flex-1 flex-col items-center justify-center gap-3 p-6 text-center">
      <h1 className="text-2xl font-bold">{d.register.unavailable}</h1>
      <div className="mt-8 opacity-70"><PingLogo size={22} /></div>
    </main>
  );
}

export function RegisterForm({ branchKey, source, paused, waiting, branch, org }: {
  branchKey: string;
  source: "qr" | "link";
  paused: boolean;
  waiting: number;
  branch: { name: string; allowAnonymous: boolean; requirePhone: boolean; askPartySize: boolean; maxPartySize: number };
  org: { name: string; logoUrl: string | null; brandColor: string | null; retentionDays: number };
}) {
  const d = useDict();
  const router = useRouter();
  const [name, setName] = useState("");
  const [phone, setPhone] = useState("");
  const [party, setParty] = useState(1);
  const [consent, setConsent] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const hasDetails = name.trim() !== "" || phone.trim() !== "";

  async function submit(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    const website = (new FormData(e.currentTarget).get("website") as string) || undefined;
    try {
      const res = await fetch("/api/public/register", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ branchKey, name, phone, partySize: branch.askPartySize ? party : null, consent, source, website }),
      });
      const json = await res.json();
      if (!res.ok) {
        const key = json.hint === "invalid_phone" ? "invalid_phone" : json.error;
        setError((d.errors as Record<string, string>)[key] ?? d.errors.generic);
        setBusy(false);
        return;
      }
      router.replace(json.path);
    } catch {
      setError(d.errors.network);
      setBusy(false);
    }
  }

  return (
    <main className="mx-auto flex w-full max-w-md flex-1 flex-col px-5 py-5">
      <header className="flex items-center justify-between">
        <div className="flex min-w-0 items-center gap-3">
          {org.logoUrl ? (
            // eslint-disable-next-line @next/next/no-img-element
            <img src={org.logoUrl} alt="" className="h-12 w-12 rounded-xl object-contain bg-surface" />
          ) : (
            <div className="grid h-12 w-12 place-items-center rounded-xl bg-fg text-xl font-bold text-bg" style={org.brandColor ? { background: org.brandColor, color: "#fff" } : undefined}>{org.name.slice(0, 1)}</div>
          )}
          <div className="min-w-0">
            <div className="truncate text-lg font-semibold">{org.name}</div>
            <div className="truncate text-sm text-muted">{branch.name}</div>
          </div>
        </div>
        <LanguageToggle />
      </header>

      <h1 className="mt-8 text-3xl font-extrabold">{d.register.title}</h1>
      <p className="mt-2 text-muted">{d.register.subtitle}</p>
      <p className="mt-3 inline-flex w-fit rounded-full bg-surface-2 px-3 py-1 text-sm font-medium tabular">{fmt(d.register.waitingNow, { n: waiting })}</p>

      {paused ? (
        <div className="mt-8 rounded-2xl border border-st-postponed/40 bg-st-postponed/10 p-4 text-st-postponed">{d.register.paused}</div>
      ) : (
        <form onSubmit={submit} className="mt-6 space-y-4" noValidate>
          <Field label={<>{d.register.name} {!branch.requirePhone && <span className="text-muted">({d.common.optional})</span>}</>} htmlFor="name">
            <Input id="name" name="name" autoComplete="given-name" maxLength={80} value={name} onChange={(e) => setName(e.target.value)} className="h-12 text-lg" />
          </Field>
          <Field label={<>{d.register.phone} {!branch.requirePhone && <span className="text-muted">({d.common.optional})</span>}</>} hint={d.register.phoneHint} htmlFor="phone">
            <Input id="phone" name="phone" type="tel" inputMode="tel" autoComplete="tel" dir="ltr" placeholder="05XXXXXXXX" maxLength={20} value={phone} onChange={(e) => setPhone(e.target.value)} className="h-12 text-lg" required={branch.requirePhone} />
          </Field>
          {branch.askPartySize && (
            <div>
              <div className="mb-1.5 text-sm font-medium">{d.register.party}</div>
              <div className="flex items-center gap-3">
                <Button type="button" variant="outline" size="icon" onClick={() => setParty((p) => Math.max(1, p - 1))} aria-label="−"><Minus className="h-4 w-4" /></Button>
                <span className="w-10 text-center text-2xl font-bold tabular" aria-live="polite">{party}</span>
                <Button type="button" variant="outline" size="icon" onClick={() => setParty((p) => Math.min(branch.maxPartySize, p + 1))} aria-label="+"><Plus className="h-4 w-4" /></Button>
              </div>
            </div>
          )}
          {/* Honeypot field for bots: hidden from people and assistive tech. */}
          <input type="text" name="website" tabIndex={-1} autoComplete="off" className="hidden" aria-hidden="true" />
          {hasDetails && (
            <label className="flex items-start gap-3 rounded-xl bg-surface-2 p-3 text-sm">
              <input type="checkbox" checked={consent} onChange={(e) => setConsent(e.target.checked)} className="mt-0.5 h-5 w-5 accent-[var(--signal)]" data-testid="consent" />
              <span>{fmt(d.register.consent, { business: org.name, days: org.retentionDays })}</span>
            </label>
          )}
          {branch.allowAnonymous && !branch.requirePhone && <p className="text-xs text-muted">{d.register.anonymousHint}</p>}
          {error && <p role="alert" className="rounded-xl bg-st-no-show/10 px-3 py-2 text-sm text-st-no-show">{error}</p>}
          <Button type="submit" size="xl" className="w-full" disabled={busy || (hasDetails && !consent) || (!branch.allowAnonymous && !hasDetails) || (branch.requirePhone && !phone.trim())} data-testid="btn-join">
            <Ticket className="h-5 w-5" /> {busy ? d.register.joining : d.register.join}
          </Button>
        </form>
      )}
      <div className="flex-1" />
      <footer className="mt-8 flex items-center justify-center gap-2 text-xs text-muted">{d.buzzer.poweredBy} <PingLogo size={16} /></footer>
    </main>
  );
}
