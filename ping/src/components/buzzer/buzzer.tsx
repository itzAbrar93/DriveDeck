"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { Bell, BellRing, Check, Clock, Footprints, Hourglass, Sun, Users, Wifi, WifiOff, X } from "lucide-react";
import type { GuestView } from "@/lib/guest";
import { useDict } from "@/lib/i18n/client";
import { fmt } from "@/lib/i18n/config";
import { getBrowserClient } from "@/lib/supabase/client";
import { playSound, startAlert, stopAlert, unlockAudio } from "@/lib/sounds";
import { Button } from "@/components/ui/button";
import { PingLogo, PingSymbol } from "@/components/brand/logo";
import { LanguageToggle } from "@/components/preferences";
import { cn } from "@/lib/utils";

type Conn = "live" | "offline";

const POLL_MS = 15_000;

function urlBase64ToUint8Array(base64: string) {
  const padding = "=".repeat((4 - (base64.length % 4)) % 4);
  const raw = atob((base64 + padding).replace(/-/g, "+").replace(/_/g, "/"));
  return Uint8Array.from([...raw].map((c) => c.charCodeAt(0)));
}

export function Buzzer({ token, initial, vapidKey }: { token: string; initial: GuestView; vapidKey: string | null }) {
  const d = useDict();
  const [view, setView] = useState<GuestView>(initial);
  const [gone, setGone] = useState(false);
  const [conn, setConn] = useState<Conn>("live");
  const [alerts, setAlerts] = useState(false);
  const [wake, setWake] = useState(false);
  const [push, setPush] = useState<"off" | "on" | "unsupported" | "ios-install">("off");
  const [busy, setBusy] = useState<string | null>(null);
  const [confirmLeave, setConfirmLeave] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [wakeSupported, setWakeSupported] = useState(false);
  const [audioOn, setAudioOn] = useState(false);
  const wakeRef = useRef<WakeLockSentinel | null>(null);
  const lastAlerted = useRef<number>(0);

  const storageKey = `ping:${initial.id}`;

  // ---------------------------------------------------------------- data
  const refresh = useCallback(async () => {
    try {
      const res = await fetch(`/api/guest/${token}`, { cache: "no-store" });
      if (res.status === 404) {
        setGone(true);
        return;
      }
      if (!res.ok) throw new Error(String(res.status));
      setView(await res.json());
      setConn("live");
    } catch {
      setConn("offline");
    }
  }, [token]);

  // Realtime signals (content-free) + polling fallback + resume handlers.
  useEffect(() => {
    const supabase = getBrowserClient();
    let debounce: ReturnType<typeof setTimeout> | null = null;
    const soon = (max: number) => {
      if (debounce) clearTimeout(debounce);
      debounce = setTimeout(refresh, 150 + Math.random() * max);
    };
    const channel = supabase
      .channel(`ping:s:${initial.id}`, { config: { private: false } })
      .on("broadcast", { event: "changed" }, () => soon(100))
      .subscribe((status) => {
        if (status === "SUBSCRIBED") {
          setConn("live");
          refresh();
        } else if (status === "CHANNEL_ERROR" || status === "TIMED_OUT") setConn("offline");
      });
    const branch = supabase
      .channel(`ping:b:${initial.branch.public_key}`, { config: { private: false } })
      .on("broadcast", { event: "queue" }, () => soon(1500))
      .subscribe();

    const poll = setInterval(refresh, POLL_MS);
    const onVisible = () => document.visibilityState === "visible" && refresh();
    const onOnline = () => refresh();
    const onOffline = () => setConn("offline");
    document.addEventListener("visibilitychange", onVisible);
    window.addEventListener("online", onOnline);
    window.addEventListener("offline", onOffline);
    return () => {
      supabase.removeChannel(channel);
      supabase.removeChannel(branch);
      clearInterval(poll);
      if (debounce) clearTimeout(debounce);
      document.removeEventListener("visibilitychange", onVisible);
      window.removeEventListener("online", onOnline);
      window.removeEventListener("offline", onOffline);
    };
  }, [initial.id, initial.branch.public_key, refresh]);

  // ---------------------------------------------------------------- alerts
  useEffect(() => {
    const saved = JSON.parse(localStorage.getItem(storageKey) || "{}") as { alerts?: boolean; lastAlerted?: number; wake?: boolean };
    lastAlerted.current = saved.lastAlerted ?? 0;
    // Restoring browser-only preferences after hydration (localStorage is unavailable during SSR).
    // eslint-disable-next-line react-hooks/set-state-in-effect
    if (saved.alerts) setAlerts(true);
    if (saved.wake) setWake(true);
    setWakeSupported("wakeLock" in navigator);
    if ("Notification" in window && Notification.permission === "granted" && vapidKey && "PushManager" in window) {
      navigator.serviceWorker?.getRegistration().then((r) => r?.pushManager.getSubscription().then((s) => s && setPush("on")));
    }
    // Any tap re-unlocks audio after a reload (browsers reset the permission per page load).
    const unlock = () => unlockAudio().then(setAudioOn);
    window.addEventListener("pointerdown", unlock, { passive: true });
    return () => window.removeEventListener("pointerdown", unlock);
  }, [storageKey, vapidKey]);

  const persist = useCallback(
    (patch: Record<string, unknown>) => {
      const cur = JSON.parse(localStorage.getItem(storageKey) || "{}");
      localStorage.setItem(storageKey, JSON.stringify({ ...cur, ...patch }));
    },
    [storageKey],
  );

  // Fire the alert for each new ping (ping_count increases while notified).
  useEffect(() => {
    if (view.status !== "notified") {
      stopAlert();
      return;
    }
    if (view.ping_count > lastAlerted.current) {
      lastAlerted.current = view.ping_count;
      persist({ lastAlerted: view.ping_count });
      startAlert(view.alert_sound);
      if (document.visibilityState === "hidden" && "Notification" in window && Notification.permission === "granted") {
        navigator.serviceWorker?.getRegistration().then((reg) =>
          reg?.showNotification(d.buzzer.notifiedTitle, {
            body: `${view.organization.name} · ${view.ticket_code}`,
            tag: `ping-${view.id}`,
            requireInteraction: true,
            icon: "/icon.svg",
          }),
        );
      }
    }
  }, [view.status, view.ping_count, view.alert_sound, view.id, view.organization.name, view.ticket_code, d.buzzer.notifiedTitle, persist]);

  useEffect(() => () => stopAlert(), []);

  // ---------------------------------------------------------------- wake lock
  const acquireWake = useCallback(async () => {
    if (!("wakeLock" in navigator)) return false;
    try {
      wakeRef.current = await navigator.wakeLock.request("screen");
      wakeRef.current.addEventListener("release", () => (wakeRef.current = null));
      return true;
    } catch {
      return false;
    }
  }, []);

  useEffect(() => {
    if (!wake) return;
    const terminal = ["completed", "cancelled", "no_show"].includes(view.status);
    if (terminal) {
      wakeRef.current?.release().catch(() => undefined);
      return;
    }
    if (!wakeRef.current) acquireWake();
    const onVisible = () => document.visibilityState === "visible" && !wakeRef.current && acquireWake();
    document.addEventListener("visibilitychange", onVisible);
    return () => document.removeEventListener("visibilitychange", onVisible);
  }, [wake, view.status, acquireWake]);

  // ---------------------------------------------------------------- actions
  async function enableAlerts() {
    const ok = await unlockAudio();
    setAudioOn(ok);
    if (ok) playSound(view.alert_sound, 0.6);
    setAlerts(true);
    persist({ alerts: true });
    if ("serviceWorker" in navigator) {
      try {
        await navigator.serviceWorker.register("/sw.js", { scope: "/" });
      } catch {
        /* ignore */
      }
    }
    if ("Notification" in window && Notification.permission === "default") {
      try {
        await Notification.requestPermission();
      } catch {
        /* ignore */
      }
    }
    if (await acquireWake()) {
      setWake(true);
      persist({ wake: true });
    }
  }

  async function enablePush() {
    const ios = /iPad|iPhone|iPod/.test(navigator.userAgent);
    const standalone = window.matchMedia("(display-mode: standalone)").matches;
    if (!vapidKey || !("serviceWorker" in navigator) || !("PushManager" in window)) {
      setPush(ios && !standalone ? "ios-install" : "unsupported");
      return;
    }
    try {
      const perm = await Notification.requestPermission();
      if (perm !== "granted") return;
      const reg = await navigator.serviceWorker.register("/sw.js", { scope: "/" });
      await navigator.serviceWorker.ready;
      const sub = await reg.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: urlBase64ToUint8Array(vapidKey) });
      const res = await fetch(`/api/guest/${token}/push`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(sub.toJSON()),
      });
      if (res.ok) setPush("on");
    } catch {
      setPush(ios && !standalone ? "ios-install" : "unsupported");
    }
  }

  async function respond(action: "coming" | "more_time" | "cancel") {
    setBusy(action);
    setError(null);
    stopAlert();
    try {
      const res = await fetch(`/api/guest/${token}/respond`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ action }),
      });
      const json = await res.json();
      if (!res.ok) {
        setError((d.errors as Record<string, string>)[json.error] ?? d.errors.generic);
        await refresh();
      } else setView(json);
    } catch {
      setError(d.errors.network);
    } finally {
      setBusy(null);
      setConfirmLeave(false);
    }
  }

  if (gone) {
    return (
      <main className="mx-auto flex w-full max-w-md flex-1 flex-col items-center justify-center gap-3 p-6 text-center">
        <h1 className="text-2xl font-bold">{d.buzzer.notFoundTitle}</h1>
        <p className="text-muted">{d.buzzer.notFoundBody}</p>
      </main>
    );
  }

  const accent = view.organization.brand_color || undefined;
  const s = view.status;
  const terminal = s === "completed" || s === "cancelled" || s === "no_show";

  return (
    <main className="mx-auto flex w-full max-w-md flex-1 flex-col px-5 pb-[max(1.25rem,env(safe-area-inset-bottom))] pt-[max(1rem,env(safe-area-inset-top))]">
      {/* Header: business identity + connection */}
      <header className="flex items-center justify-between gap-3">
        <div className="flex min-w-0 items-center gap-3">
          {view.organization.logo_url ? (
            // eslint-disable-next-line @next/next/no-img-element
            <img src={view.organization.logo_url} alt="" className="h-11 w-11 shrink-0 rounded-xl object-contain bg-surface" />
          ) : (
            <div className="grid h-11 w-11 shrink-0 place-items-center rounded-xl bg-fg text-lg font-bold text-bg" style={accent ? { background: accent, color: "#fff" } : undefined}>
              {view.organization.name.slice(0, 1)}
            </div>
          )}
          <div className="min-w-0">
            <div className="truncate font-semibold">{view.organization.name}</div>
            <div className="truncate text-sm text-muted">{view.branch.name}</div>
          </div>
        </div>
        <div className="flex items-center gap-1">
          <span
            role="status"
            data-testid="connection"
            data-state={conn}
            className={cn("inline-flex items-center gap-1 rounded-full px-2 py-1 text-xs font-semibold", conn === "live" ? "bg-st-arrived/12 text-st-arrived" : "bg-st-postponed/15 text-st-postponed")}
          >
            {conn === "live" ? <Wifi className="h-3.5 w-3.5" /> : <WifiOff className="h-3.5 w-3.5" />}
            {conn === "live" ? d.buzzer.online : d.buzzer.offline}
          </span>
          <LanguageToggle className="h-8 px-2 text-xs" />
        </div>
      </header>

      {/* Ticket */}
      <section className="mt-6 rounded-[28px] border border-border bg-surface p-6 text-center shadow-sm">
        <div className="text-sm font-medium text-muted">{d.buzzer.ticket}</div>
        <div data-testid="ticket-code" className="ticket mt-1 text-7xl" dir="ltr">
          {view.ticket_code}
        </div>
        {(view.customer_name || view.party_size) && (
          <div className="mt-2 flex items-center justify-center gap-3 text-sm text-muted">
            {view.customer_name && <span>{view.customer_name}</span>}
            {view.party_size && (
              <span className="inline-flex items-center gap-1"><Users className="h-4 w-4" />{fmt(d.buzzer.partyOf, { n: view.party_size })}</span>
            )}
          </div>
        )}

        <StatusPanel view={view} />

        {s === "waiting" && (
          <div className="mt-6 grid grid-cols-3 gap-2">
            <Metric label={d.buzzer.position} value={view.position ?? "–"} testId="position" />
            <Metric label={d.buzzer.ahead} value={view.ahead ?? 0} testId="ahead" />
            <Metric
              label={d.buzzer.eta}
              value={view.ahead === 0 ? d.buzzer.youAreNext : view.eta_minutes != null && view.eta_minutes >= 1 ? fmt(d.buzzer.etaValue, { n: view.eta_minutes }) : d.buzzer.lessThanMinute}
              small
            />
          </div>
        )}
      </section>

      {error && <p role="alert" className="mt-3 rounded-xl bg-st-no-show/10 px-3 py-2 text-sm text-st-no-show">{error}</p>}

      {/* Responses when called */}
      {(s === "notified" || s === "acknowledged") && (
        <div className="mt-4 grid gap-2">
          {s === "notified" && (
            <Button size="xl" onClick={() => respond("coming")} disabled={!!busy} data-testid="btn-coming">
              <Footprints className="h-5 w-5" /> {d.buzzer.imComing}
            </Button>
          )}
          <Button size="lg" variant="outline" onClick={() => respond("more_time")} disabled={!!busy} data-testid="btn-more-time">
            <Hourglass className="h-5 w-5" /> {d.buzzer.moreTime}
          </Button>
        </div>
      )}

      {/* Alert controls */}
      {!terminal && (
        <section className="mt-4 space-y-2">
          {!alerts || !audioOn ? (
            <button
              type="button"
              onClick={enableAlerts}
              data-testid="btn-enable-alerts"
              className="flex w-full items-center gap-3 rounded-2xl border-2 border-dashed border-signal/60 bg-signal/5 px-4 py-3 text-start"
            >
              <Bell className="h-6 w-6 shrink-0 text-signal-text" />
              <span>
                <span className="block font-semibold">{d.buzzer.enableAlerts}</span>
                <span className="block text-sm text-muted">{d.buzzer.alertsHint}</span>
              </span>
            </button>
          ) : (
            <div className="flex items-center justify-between rounded-2xl bg-surface-2 px-4 py-3">
              <span className="inline-flex items-center gap-2 text-sm font-medium"><BellRing className="h-5 w-5 text-st-arrived" />{d.buzzer.alertsOn}</span>
              <Button size="sm" variant="ghost" onClick={() => playSound(view.alert_sound)}>{d.buzzer.testSound}</Button>
            </div>
          )}
          <div className="flex flex-wrap gap-2 text-sm">
            {wakeSupported && (
              <button
                type="button"
                onClick={async () => {
                  if (await acquireWake()) {
                    setWake(true);
                    persist({ wake: true });
                  }
                }}
                className={cn("inline-flex items-center gap-1.5 rounded-full border px-3 py-1.5", wake ? "border-st-arrived/40 text-st-arrived" : "border-border")}
              >
                <Sun className="h-4 w-4" /> {wake ? d.buzzer.screenOn : d.buzzer.keepScreenOn}
              </button>
            )}
            {push !== "on" && push !== "unsupported" && (
              <button type="button" onClick={enablePush} className="inline-flex items-center gap-1.5 rounded-full border border-border px-3 py-1.5">
                <Bell className="h-4 w-4" /> {d.buzzer.pushEnable}
              </button>
            )}
            {push === "on" && <span className="inline-flex items-center gap-1.5 rounded-full border border-st-arrived/40 px-3 py-1.5 text-st-arrived"><Check className="h-4 w-4" />{d.buzzer.pushOn}</span>}
          </div>
          {push === "ios-install" && <p className="text-xs text-muted">{d.buzzer.pushIosHint}</p>}
          <details className="rounded-xl text-xs text-muted">
            <summary className="cursor-pointer py-1">{d.buzzer.limitsTitle}</summary>
            <p className="pt-1 leading-relaxed">{d.buzzer.limitsBody}</p>
          </details>
        </section>
      )}

      <div className="flex-1" />

      {/* Leave queue */}
      {(s === "waiting" || s === "notified" || s === "acknowledged" || s === "postponed") && (
        <div className="mt-6">
          {confirmLeave ? (
            <div className="rounded-2xl border border-border p-3 text-center">
              <p className="mb-3 text-sm">{d.buzzer.cancelConfirm}</p>
              <div className="grid grid-cols-2 gap-2">
                <Button variant="outline" onClick={() => setConfirmLeave(false)}>{d.common.no}</Button>
                <Button variant="danger" onClick={() => respond("cancel")} disabled={!!busy} data-testid="btn-confirm-leave">{d.common.yes}</Button>
              </div>
            </div>
          ) : (
            <button type="button" onClick={() => setConfirmLeave(true)} className="mx-auto flex items-center gap-1 text-sm text-muted underline-offset-4 hover:underline" data-testid="btn-leave">
              <X className="h-4 w-4" /> {d.buzzer.cancelWaiting}
            </button>
          )}
        </div>
      )}

      <footer className="mt-6 flex items-center justify-center gap-2 text-xs text-muted">
        {d.buzzer.poweredBy} <PingLogo size={16} />
      </footer>

      {s === "notified" && <TurnOverlay view={view} busy={!!busy} onComing={() => respond("coming")} onMoreTime={() => respond("more_time")} />}
    </main>
  );
}

function Metric({ label, value, small, testId }: { label: string; value: React.ReactNode; small?: boolean; testId?: string }) {
  return (
    <div className="rounded-2xl bg-surface-2 px-2 py-3">
      <div className="text-[11px] font-medium uppercase tracking-wide text-muted">{label}</div>
      <div data-testid={testId} className={cn("mt-1 font-bold tabular", small ? "text-base leading-7" : "text-3xl")}>{value}</div>
    </div>
  );
}

function StatusPanel({ view }: { view: GuestView }) {
  const d = useDict();
  const map: Record<string, [string, string, React.ReactNode]> = {
    waiting: [d.buzzer.waitingTitle, d.buzzer.waitingBody, <Clock key="i" className="h-5 w-5" />],
    notified: [d.buzzer.notifiedTitle, d.buzzer.notifiedBody, <BellRing key="i" className="h-5 w-5" />],
    acknowledged: [d.buzzer.acknowledgedTitle, d.buzzer.acknowledgedBody, <Footprints key="i" className="h-5 w-5" />],
    postponed: [d.buzzer.postponedTitle, d.buzzer.postponedBody, <Hourglass key="i" className="h-5 w-5" />],
    arrived: [d.buzzer.arrivedTitle, d.buzzer.arrivedBody, <Check key="i" className="h-5 w-5" />],
    completed: [d.buzzer.completedTitle, d.buzzer.completedBody, <Check key="i" className="h-5 w-5" />],
    cancelled: [d.buzzer.cancelledTitle, d.buzzer.cancelledBody, <X key="i" className="h-5 w-5" />],
    no_show: [d.buzzer.noShowTitle, d.buzzer.noShowBody, <X key="i" className="h-5 w-5" />],
  };
  const [title, body, icon] = map[view.status];
  return (
    <div data-testid="status" data-status={view.status} className="mt-5 rounded-2xl px-4 py-3 text-start" style={{ background: "color-mix(in oklab, var(--st-" + view.status.replace("_", "-") + ") 10%, transparent)" }}>
      <div className="flex items-center gap-2 font-semibold" style={{ color: "var(--st-" + view.status.replace("_", "-") + ")" }}>
        {icon} {title}
      </div>
      <p className="mt-1 text-sm text-muted">{body}</p>
    </div>
  );
}

/** Full-screen "Your turn" takeover shown while the customer is pinged and hasn't responded. */
function TurnOverlay({ view, busy, onComing, onMoreTime }: { view: GuestView; busy: boolean; onComing: () => void; onMoreTime: () => void }) {
  const d = useDict();
  // Flash the tab title so a backgrounded tab (desktop, Android tab strip) still draws attention.
  useEffect(() => {
    const original = document.title;
    const alertTitle = `🔔 ${view.ticket_code} · ${d.buzzer.notifiedTitle}`;
    let on = false;
    const id = setInterval(() => {
      on = !on;
      document.title = on ? alertTitle : original;
    }, 1000);
    return () => {
      clearInterval(id);
      document.title = original;
    };
  }, [view.ticket_code, d.buzzer.notifiedTitle]);
  return (
    <div role="alertdialog" aria-modal="true" aria-labelledby="turn-title" data-testid="turn-overlay" className="ping-flash fixed inset-0 z-50 flex flex-col items-center justify-between p-6 text-signal-ink" onPointerDown={() => unlockAudio()}>
      <div className="pt-[env(safe-area-inset-top)] text-center font-semibold opacity-80">{view.organization.name} · {view.branch.name}</div>
      <div className="flex flex-col items-center text-center">
        <div className="relative mb-8 grid h-40 w-40 place-items-center">
          <span className="ping-ripple absolute inset-0 rounded-full border-[6px] border-signal-ink/40" />
          <span className="ping-ripple ping-ripple-delay absolute inset-0 rounded-full border-[6px] border-signal-ink/30" />
          <PingSymbol width={112} height={112} />
        </div>
        <h1 id="turn-title" className="text-4xl font-extrabold leading-tight">{d.buzzer.notifiedTitle}</h1>
        <p className="mt-2 text-lg font-medium opacity-80">{d.buzzer.notifiedBody}</p>
        <div className="ticket mt-6 text-8xl" dir="ltr">{view.ticket_code}</div>
        {view.ping_count > 1 && <p className="mt-2 text-sm font-semibold opacity-70">{fmt(d.buzzer.callAgainHint, { n: view.ping_count })}</p>}
      </div>
      <div className="grid w-full max-w-md gap-3 pb-[env(safe-area-inset-bottom)]">
        <Button size="xl" variant="ink" className="h-16 text-xl" onClick={onComing} disabled={busy} data-testid="overlay-coming">
          <Footprints className="h-6 w-6" /> {d.buzzer.imComing}
        </Button>
        <Button size="lg" variant="ghost" className="border-2 border-signal-ink/30 text-signal-ink hover:bg-black/5" onClick={onMoreTime} disabled={busy} data-testid="overlay-more-time">
          <Hourglass className="h-5 w-5" /> {d.buzzer.moreTime}
        </Button>
      </div>
    </div>
  );
}
