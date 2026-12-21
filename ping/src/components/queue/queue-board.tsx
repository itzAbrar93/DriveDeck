"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import { BellRing, Check, CheckCheck, ChevronDown, ChevronUp, Clock, Footprints, Hourglass, Link2, MoreHorizontal, Plus, QrCode, Search, Ticket, Undo2, Users, Wifi, WifiOff, Zap } from "lucide-react";
import { useDict } from "@/lib/i18n/client";
import { fmt } from "@/lib/i18n/config";
import { getBrowserClient } from "@/lib/supabase/client";
import type { Branch, QueueSession, QueueStatus } from "@/lib/types";
import { SESSION_COLUMNS } from "@/lib/types";
import { canDo, STATUS_COLOR, type StaffAction } from "@/lib/queue/lifecycle";
import { Button } from "@/components/ui/button";
import { Input, Field, Textarea } from "@/components/ui/input";
import { Badge, Stat } from "@/components/ui/card";
import { Dialog } from "@/components/ui/dialog";
import { Switch } from "@/components/ui/switch";
import { useToast } from "@/components/ui/toast";
import { cn } from "@/lib/utils";
import { api, ApiError, errorText } from "./api";
import { ShareDialog, type ShareTarget } from "./share-dialog";
import { since, clock } from "./time";
import { setAccepting } from "@/app/dashboard/actions";

type Tab = "waiting" | "called" | "arrived" | "history";
const CALLED: QueueStatus[] = ["notified", "acknowledged", "postponed"];
const HISTORY: QueueStatus[] = ["completed", "cancelled", "no_show"];

interface Props {
  branch: Branch;
  branches: { id: string; name: string }[];
  initial: QueueSession[];
  canManage: boolean;
  operational: boolean;
  orgName: string;
  linkTemplate: string;
  channels: { sms: boolean; whatsapp: boolean; smsLive: boolean; whatsappLive: boolean };
  registrationUrl: string;
}

export function QueueBoard(props: Props) {
  const { branch, operational } = props;
  const d = useDict();
  const toast = useToast();
  const router = useRouter();
  const [rows, setRows] = useState<Map<string, QueueSession>>(() => new Map(props.initial.map((s) => [s.id, s])));
  const [live, setLive] = useState(true);
  const [now, setNow] = useState(() => Date.now());
  const [tab, setTab] = useState<Tab>("waiting");
  const [query, setQuery] = useState("");
  const [pending, setPending] = useState<Set<string>>(new Set());
  const [share, setShare] = useState<ShareTarget | null>(null);
  const [editing, setEditing] = useState<QueueSession | null>(null);
  const [historyFor, setHistoryFor] = useState<QueueSession | null>(null);
  const [accepting, setAcceptingState] = useState(branch.accepting_customers);
  const [showRegQr, setShowRegQr] = useState(false);

  // ------------------------------------------------------------ sync
  const upsert = useCallback((s: QueueSession) => {
    setRows((prev) => {
      const cur = prev.get(s.id);
      if (cur && cur.version > s.version) return prev; // ignore stale events
      const next = new Map(prev);
      next.set(s.id, s);
      return next;
    });
  }, []);

  const resync = useCallback(async () => {
    const supabase = getBrowserClient();
    const sinceIso = new Date(Date.now() - 36 * 3600 * 1000).toISOString();
    const { data, error } = await supabase.from("queue_sessions").select(SESSION_COLUMNS).eq("branch_id", branch.id).gte("created_at", sinceIso).order("sort_key").limit(1000);
    if (error) {
      setLive(false);
      return;
    }
    // Merge rather than replace: a realtime event may have arrived while this snapshot was in flight,
    // and must not be overwritten by an older version of the row (or dropped entirely).
    setRows((prev) => {
      const next = new Map(prev);
      for (const s of data as unknown as QueueSession[]) {
        const cur = next.get(s.id);
        if (!cur || cur.version <= s.version) next.set(s.id, s);
      }
      return next;
    });
  }, [branch.id]);

  useEffect(() => {
    const supabase = getBrowserClient();
    let channel: ReturnType<typeof supabase.channel> | null = null;
    let cancelled = false;
    // postgres_changes is filtered by RLS using the JWT given when joining, so make sure the
    // realtime connection carries the signed-in user's token before subscribing.
    (async () => {
      const { data } = await supabase.auth.getSession();
      if (data.session) supabase.realtime.setAuth(data.session.access_token);
      if (cancelled) return;
      channel = supabase
      .channel(`staff:${branch.id}`)
      .on("postgres_changes", { event: "*", schema: "public", table: "queue_sessions", filter: `branch_id=eq.${branch.id}` }, (payload) => {
        if (payload.new && "id" in payload.new) {
          const { guest_nonce: _omit, ...row } = payload.new as QueueSession & { guest_nonce?: string };
          void _omit;
          upsert(row as QueueSession);
        }
      })
      // SUBSCRIBED can arrive before the server-side postgres_changes listener is ready; changes made
      // in that gap are only visible to a fresh fetch, so resync again once Realtime confirms it.
      .on("system", {}, (payload: { extension?: string; status?: string }) => {
        if (payload?.extension === "postgres_changes" && payload?.status === "ok") resync();
      })
      .subscribe((status) => {
        if (status === "SUBSCRIBED") {
          setLive(true);
          resync();
        } else if (status === "CHANNEL_ERROR" || status === "TIMED_OUT" || status === "CLOSED") setLive(false);
      });
    })();
    const tick = setInterval(() => setNow(Date.now()), 10_000);
    const poll = setInterval(resync, 30_000);
    const onVisible = () => document.visibilityState === "visible" && resync();
    const onOnline = () => resync();
    document.addEventListener("visibilitychange", onVisible);
    window.addEventListener("online", onOnline);
    return () => {
      cancelled = true;
      if (channel) supabase.removeChannel(channel);
      clearInterval(tick);
      clearInterval(poll);
      document.removeEventListener("visibilitychange", onVisible);
      window.removeEventListener("online", onOnline);
    };
  }, [branch.id, upsert, resync]);

  // ------------------------------------------------------------ derived
  const all = useMemo(() => [...rows.values()], [rows]);
  // "Today" = the branch's most recent service date among loaded rows.
  const serviceDate = useMemo(() => all.reduce((m, s) => (s.service_date > m ? s.service_date : m), ""), [all]);
  const todays = useMemo(() => all.filter((s) => s.service_date === serviceDate), [all, serviceDate]);
  // Active sessions from a previous day (e.g. past midnight) still need attention.
  const active = useMemo(() => all.filter((s) => !HISTORY.includes(s.status)), [all]);

  const waiting = useMemo(() => active.filter((s) => s.status === "waiting").sort((a, b) => a.sort_key - b.sort_key), [active]);
  const called = useMemo(() => active.filter((s) => CALLED.includes(s.status)).sort((a, b) => (b.notified_at ?? b.updated_at).localeCompare(a.notified_at ?? a.updated_at)), [active]);
  const arrived = useMemo(() => active.filter((s) => s.status === "arrived").sort((a, b) => (b.arrived_at ?? "").localeCompare(a.arrived_at ?? "")), [active]);
  const history = useMemo(() => todays.filter((s) => HISTORY.includes(s.status)).sort((a, b) => b.updated_at.localeCompare(a.updated_at)), [todays]);

  const stats = useMemo(() => {
    const waits = todays.filter((s) => s.notified_at).map((s) => (new Date(s.notified_at!).getTime() - new Date(s.created_at).getTime()) / 60000);
    return {
      waiting: waiting.length,
      called: called.length,
      avgWait: waits.length ? Math.round(waits.reduce((a, b) => a + b, 0) / waits.length) : null,
      served: todays.filter((s) => s.status === "completed").length,
      noShow: todays.filter((s) => s.status === "no_show").length,
    };
  }, [todays, waiting.length, called.length]);

  const q = query.trim().toLowerCase();
  const matches = (s: QueueSession) =>
    !q || s.ticket_code.toLowerCase().includes(q) || (s.customer_name ?? "").toLowerCase().includes(q) || (s.customer_phone ?? "").includes(q.replace(/\s/g, ""));

  // ------------------------------------------------------------ actions
  const withPending = async (id: string, fn: () => Promise<void>) => {
    if (pending.has(id)) return; // prevent double taps
    setPending((p) => new Set(p).add(id));
    try {
      await fn();
    } catch (e) {
      toast(errorText(d.errors, e), "error");
      if (e instanceof ApiError && (e.code === "conflict" || e.code === "invalid_transition" || e.code === "not_found")) await resync();
    } finally {
      setPending((p) => {
        const n = new Set(p);
        n.delete(id);
        return n;
      });
    }
  };

  const act = (s: QueueSession, action: StaffAction) =>
    withPending(s.id, async () => {
      const res = await api<{ status: QueueStatus; version: number; ping_count: number }>(`/api/sessions/${s.id}/action`, { body: { action, version: s.version } });
      const stamp = new Date().toISOString();
      upsert({
        ...s,
        status: res.status,
        version: res.version,
        ping_count: res.ping_count ?? s.ping_count,
        last_pinged_at: action === "ping" ? stamp : s.last_pinged_at,
        notified_at: action === "ping" ? stamp : s.notified_at,
        customer_response: action === "ping" ? null : s.customer_response,
        updated_at: stamp,
      });
    });

  const move = (s: QueueSession, direction: "up" | "down" | "top" | "bottom") =>
    withPending(s.id, async () => {
      await api(`/api/sessions/${s.id}/move`, { body: { direction, version: s.version } });
      await resync();
    });

  const openLink = (s: QueueSession) =>
    withPending(s.id, async () => {
      const r = await api<{ url: string }>(`/api/sessions/${s.id}/link`);
      setShare({ id: s.id, ticket_code: s.ticket_code, url: r.url, phone: s.customer_phone });
    });

  const rotateLink = (s: QueueSession) =>
    withPending(s.id, async () => {
      if (!confirm(d.queue.rotateLinkConfirm)) return;
      const r = await api<{ url: string }>(`/api/sessions/${s.id}/link`, { method: "POST", body: {} });
      setShare({ id: s.id, ticket_code: s.ticket_code, url: r.url, phone: s.customer_phone });
    });

  const erase = (s: QueueSession) =>
    withPending(s.id, async () => {
      if (!confirm(d.queue.eraseConfirm)) return;
      await api(`/api/sessions/${s.id}/erase`, { body: {} });
      await resync();
    });

  const message = (t: ShareTarget) => fmt(props.linkTemplate, { business: props.orgName, branch: branch.name, ticket: t.ticket_code, link: t.url });

  const lists: Record<Tab, QueueSession[]> = { waiting, called, arrived, history };
  const empty: Record<Tab, string> = { waiting: d.queue.emptyWaiting, called: d.queue.emptyCalled, arrived: d.queue.emptyArrived, history: d.queue.emptyHistory };
  const titles: Record<Tab, string> = { waiting: d.queue.tabWaiting, called: d.queue.tabCalled, arrived: d.queue.tabArrived, history: d.queue.tabHistory };

  const cardProps = { now, pending, operational, onAct: act, onMove: move, onLink: openLink, onRotate: rotateLink, onEdit: setEditing, onHistory: setHistoryFor, onErase: props.canManage ? erase : undefined, cooldown: branch.ping_cooldown_seconds, timeout: branch.response_timeout_seconds };

  return (
    <div className="mx-auto flex max-w-[1600px] flex-col gap-4 p-4 lg:p-6">
      {/* Top bar */}
      <div className="flex flex-wrap items-center gap-3">
        {props.branches.length > 1 ? (
          <select aria-label={d.nav.switchBranch} className="h-10 rounded-xl border border-border bg-surface px-3 text-base font-semibold" value={branch.id} onChange={(e) => router.push(`/dashboard/queue/${e.target.value}`)}>
            {props.branches.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
          </select>
        ) : (
          <h1 className="text-xl font-bold">{branch.name}</h1>
        )}
        <span data-testid="staff-connection" data-state={live ? "live" : "offline"} className={cn("inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold", live ? "bg-st-arrived/12 text-st-arrived" : "bg-st-postponed/15 text-st-postponed")}>
          {live ? <Wifi className="h-3.5 w-3.5" /> : <WifiOff className="h-3.5 w-3.5" />} {live ? d.queue.live : d.queue.reconnecting}
        </span>
        {!operational && <Badge className="bg-st-no-show/12 text-st-no-show">{d.queue.readOnly}</Badge>}
        <div className="flex-1" />
        <Button variant="outline" size="sm" onClick={() => setShowRegQr(true)}><QrCode className="h-4 w-4" /> {d.queue.registrationLink}</Button>
        {props.canManage && (
          <div className="rounded-xl border border-border bg-surface px-3">
            <Switch
              label={accepting ? d.queue.accepting : d.queue.paused}
              checked={accepting}
              onChange={async (v) => {
                setAcceptingState(v);
                const r = await setAccepting(branch.id, v);
                if (r?.error) {
                  setAcceptingState(!v);
                  toast((d.errors as Record<string, string>)[r.error] ?? d.errors.generic, "error");
                }
              }}
            />
          </div>
        )}
      </div>

      {/* Stats */}
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        <Stat label={d.queue.statWaiting} value={<span data-testid="stat-waiting">{stats.waiting}</span>} />
        <Stat label={d.queue.statCalled} value={stats.called} />
        <Stat label={d.queue.statAvgWait} value={stats.avgWait == null ? "–" : `${stats.avgWait} ${d.common.min}`} />
        <Stat label={d.queue.statServed} value={stats.served} sub={stats.noShow ? `${d.queue.statNoShow}: ${stats.noShow}` : undefined} />
      </div>

      <AddCustomer branch={branch} disabled={!operational} onCreated={(t) => { setShare(t); resync(); }} />

      {/* Search + tabs (tabs on small screens, columns on wide screens) */}
      <div className="flex flex-wrap items-center gap-3">
        <div className="relative min-w-60 flex-1">
          <Search className="pointer-events-none absolute start-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted" />
          <Input value={query} onChange={(e) => setQuery(e.target.value)} placeholder={d.queue.searchPlaceholder} className="h-11 ps-9" aria-label={d.common.search} />
        </div>
        <div role="tablist" className="flex gap-1 rounded-xl bg-surface-2 p-1 xl:hidden">
          {(Object.keys(lists) as Tab[]).map((t) => (
            <button key={t} role="tab" aria-selected={tab === t} onClick={() => setTab(t)} className={cn("rounded-lg px-3 py-1.5 text-sm font-semibold", tab === t ? "bg-surface shadow-sm" : "text-muted")}>
              {titles[t]} <span className="tabular opacity-70">{lists[t].length}</span>
            </button>
          ))}
        </div>
      </div>

      <div className="grid gap-4 xl:grid-cols-4">
        {(Object.keys(lists) as Tab[]).map((t) => (
          <section key={t} data-testid={`col-${t}`} className={cn("min-w-0 space-y-2", tab === t ? "block" : "hidden xl:block")}>
            <h2 className="hidden items-center justify-between px-1 text-sm font-bold text-muted xl:flex">
              {titles[t]} <span className="tabular">{lists[t].length}</span>
            </h2>
            {lists[t].filter(matches).length === 0 ? (
              <p className="rounded-2xl border border-dashed border-border px-4 py-8 text-center text-sm text-muted">{empty[t]}</p>
            ) : (
              lists[t].filter(matches).map((s, i) => <SessionCard key={s.id} s={s} index={t === "waiting" ? i : undefined} isLast={t === "waiting" && i === waiting.length - 1} {...cardProps} />)
            )}
          </section>
        ))}
      </div>

      <ShareDialog target={share} onClose={() => setShare(null)} message={message} channels={props.channels} />
      {editing && <EditDialog s={editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); resync(); }} maxParty={branch.max_party_size} />}
      {historyFor && <HistoryDialog s={historyFor} onClose={() => setHistoryFor(null)} />}
      {showRegQr && <RegistrationQr url={props.registrationUrl} onClose={() => setShowRegQr(false)} />}
    </div>
  );
}

// ----------------------------------------------------------------------------- add customer

function AddCustomer({ branch, disabled, onCreated }: { branch: Branch; disabled: boolean; onCreated: (t: ShareTarget) => void }) {
  const d = useDict();
  const toast = useToast();
  const [name, setName] = useState("");
  const [phone, setPhone] = useState("");
  const [party, setParty] = useState("");
  const [notes, setNotes] = useState("");
  const [busy, setBusy] = useState(false);
  const [showNotes, setShowNotes] = useState(false);

  async function create(quick: boolean) {
    if (busy) return;
    setBusy(true);
    try {
      const body = quick
        ? { branchId: branch.id }
        : { branchId: branch.id, name, phone, partySize: party ? Number(party) : null, notes };
      const r = await api<{ id: string; ticket_code: string; url: string }>("/api/sessions", { body });
      toast(fmt(d.queue.ticketCreated, { code: r.ticket_code }), "success");
      onCreated({ id: r.id, ticket_code: r.ticket_code, url: r.url, phone: quick ? null : phone.trim() ? phone : null });
      setName("");
      setPhone("");
      setParty("");
      setNotes("");
      setShowNotes(false);
    } catch (e) {
      toast(errorText(d.errors, e), "error");
    } finally {
      setBusy(false);
    }
  }

  return (
    <form
      onSubmit={(e) => { e.preventDefault(); create(false); }}
      className="rounded-2xl border border-border bg-surface p-3"
      aria-label={d.queue.addCustomer}
    >
      <div className="flex flex-wrap items-end gap-2">
        <div className="min-w-40 flex-[2]">
          <label className="sr-only" htmlFor="add-name">{d.queue.nameOptional}</label>
          <Input id="add-name" value={name} onChange={(e) => setName(e.target.value)} placeholder={d.queue.nameOptional} className="h-12 text-base" maxLength={80} disabled={disabled} />
        </div>
        <div className="min-w-40 flex-[2]">
          <label className="sr-only" htmlFor="add-phone">{d.queue.phoneOptional}</label>
          <Input id="add-phone" value={phone} onChange={(e) => setPhone(e.target.value)} placeholder={d.queue.phoneOptional} className="h-12 text-base" type="tel" inputMode="tel" dir="ltr" maxLength={20} disabled={disabled} />
        </div>
        {branch.ask_party_size && (
          <div className="w-24">
            <label className="sr-only" htmlFor="add-party">{d.common.partySize}</label>
            <Input id="add-party" value={party} onChange={(e) => setParty(e.target.value.replace(/\D/g, ""))} placeholder={d.common.partySize} className="h-12 text-base" inputMode="numeric" maxLength={3} disabled={disabled} />
          </div>
        )}
        <Button type="button" variant="ghost" size="icon" className="h-12 w-12" onClick={() => setShowNotes((v) => !v)} aria-label={d.common.notes} aria-expanded={showNotes}>
          <MoreHorizontal className="h-5 w-5" />
        </Button>
        <Button type="submit" size="xl" disabled={busy || disabled} data-testid="btn-add">
          <Plus className="h-5 w-5" /> {busy ? d.queue.adding : d.queue.add}
        </Button>
        <Button type="button" size="xl" variant="ink" onClick={() => create(true)} disabled={busy || disabled} title={d.queue.quickTicketHint} data-testid="btn-quick">
          <Zap className="h-5 w-5" /> {d.queue.quickTicket}
        </Button>
      </div>
      {showNotes && <Textarea value={notes} onChange={(e) => setNotes(e.target.value)} placeholder={d.common.notes} className="mt-2" maxLength={300} />}
    </form>
  );
}

// ----------------------------------------------------------------------------- card

function SessionCard({ s, index, isLast, now, pending, operational, onAct, onMove, onLink, onRotate, onEdit, onHistory, onErase, cooldown, timeout }: {
  s: QueueSession; index?: number; isLast?: boolean; now: number; pending: Set<string>; operational: boolean;
  onAct: (s: QueueSession, a: StaffAction) => void; onMove: (s: QueueSession, d: "up" | "down" | "top" | "bottom") => void;
  onLink: (s: QueueSession) => void; onRotate: (s: QueueSession) => void; onEdit: (s: QueueSession) => void; onHistory: (s: QueueSession) => void; onErase?: (s: QueueSession) => void;
  cooldown: number; timeout: number;
}) {
  const d = useDict();
  const [menu, setMenu] = useState(false);
  const busy = pending.has(s.id) || !operational;
  const coolingDown = !!s.last_pinged_at && now - new Date(s.last_pinged_at).getTime() < cooldown * 1000;
  const overdue = s.status === "notified" && !!s.notified_at && now - new Date(s.notified_at).getTime() > timeout * 1000;
  const terminal = ["completed", "cancelled", "no_show"].includes(s.status);

  const primary: { action: StaffAction; label: string; icon: React.ReactNode; variant: "primary" | "success" | "ink" | "outline" }[] = [];
  if (s.status === "waiting" || s.status === "postponed") primary.push({ action: "ping", label: d.queue.ping, icon: <BellRing className="h-5 w-5" />, variant: "primary" });
  if (s.status === "notified" || s.status === "acknowledged") primary.push({ action: "arrive", label: d.queue.arrived, icon: <Check className="h-5 w-5" />, variant: "success" });
  if (s.status === "notified" || s.status === "acknowledged") primary.push({ action: "ping", label: d.queue.pingAgain, icon: <BellRing className="h-5 w-5" />, variant: "outline" });
  if (s.status === "arrived") primary.push({ action: "complete", label: d.queue.complete, icon: <CheckCheck className="h-5 w-5" />, variant: "ink" });
  if (s.status === "postponed" || s.status === "no_show") primary.push({ action: "requeue", label: d.queue.requeue, icon: <Undo2 className="h-5 w-5" />, variant: "outline" });

  const secondary: { id: string; label: string; run: () => void; danger?: boolean; show: boolean }[] = [
    { id: "arrive", label: d.queue.arrived, run: () => onAct(s, "arrive"), show: s.status === "waiting" || s.status === "postponed" },
    { id: "complete", label: d.queue.complete, run: () => onAct(s, "complete"), show: canDo("complete", s.status) && s.status !== "arrived" },
    { id: "postpone", label: d.queue.postpone, run: () => onAct(s, "postpone"), show: canDo("postpone", s.status) },
    { id: "top", label: d.queue.moveTop, run: () => onMove(s, "top"), show: s.status === "waiting" && index !== 0 },
    { id: "bottom", label: d.queue.moveBottom, run: () => onMove(s, "bottom"), show: s.status === "waiting" && !isLast },
    { id: "edit", label: d.queue.edit, run: () => onEdit(s), show: !terminal },
    { id: "copy-link", label: d.queue.copyLink, run: () => onLink(s), show: !terminal },
    { id: "rotate-link", label: d.queue.rotateLink, run: () => onRotate(s), show: !terminal },
    { id: "history", label: d.queue.history, run: () => onHistory(s), show: true },
    { id: "no-show", label: d.queue.noShow, run: () => confirm(d.queue.noShowConfirm) && onAct(s, "no_show"), danger: true, show: canDo("no_show", s.status) },
    { id: "cancel", label: d.queue.cancel, run: () => confirm(d.queue.cancelConfirm) && onAct(s, "cancel"), danger: true, show: canDo("cancel", s.status) },
    { id: "erase", label: d.queue.erase, run: () => onErase?.(s), danger: true, show: !!onErase && !s.pii_purged_at },
  ].filter((x) => x.show);

  return (
    <article
      data-testid="session-card"
      data-ticket={s.ticket_code}
      data-status={s.status}
      className={cn("row-in rounded-2xl border bg-surface p-3 transition-colors", overdue ? "border-st-no-show/60 ring-2 ring-st-no-show/20" : s.status === "notified" ? "border-signal/60" : "border-border")}
    >
      <div className="flex items-start gap-3">
        {index !== undefined && <div className="mt-1 w-6 text-center text-xs font-bold text-muted tabular">{index + 1}</div>}
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2">
            <span className="ticket text-2xl" dir="ltr">{s.ticket_code}</span>
            <Badge className={STATUS_COLOR[s.status]}>{d.status[s.status]}</Badge>
            {s.customer_response === "coming" && s.status !== "acknowledged" && <Badge className="bg-st-acknowledged/12 text-st-acknowledged"><Footprints className="h-3 w-3" />{d.queue.responseComing}</Badge>}
            {s.customer_response === "more_time" && <Badge className="bg-st-postponed/15 text-st-postponed"><Hourglass className="h-3 w-3" />{d.queue.responseMoreTime}</Badge>}
            {overdue && <Badge className="bg-st-no-show/12 text-st-no-show">{d.queue.noResponse}</Badge>}
          </div>
          <div className="mt-0.5 flex flex-wrap items-center gap-x-3 gap-y-0.5 text-sm text-muted">
            <span className="font-medium text-fg">{s.customer_name || d.common.anonymous}</span>
            {s.customer_phone && <span dir="ltr" className="tabular">{s.customer_phone}</span>}
            {s.party_size && <span className="inline-flex items-center gap-1"><Users className="h-3.5 w-3.5" />{s.party_size}</span>}
            {s.source !== "staff" && <span className="inline-flex items-center gap-1"><QrCode className="h-3.5 w-3.5" />{d.queue.selfRegistered}</span>}
          </div>
          <div className="mt-0.5 flex flex-wrap items-center gap-x-3 text-xs text-muted">
            <span className="inline-flex items-center gap-1"><Clock className="h-3 w-3" />{fmt(d.queue.waitedFor, { t: since(s.created_at, now, d.common) })}</span>
            {s.last_pinged_at && !terminal && <span>{fmt(d.queue.pingedAgo, { t: since(s.last_pinged_at, now, d.common) })}{s.ping_count > 1 && ` · ${fmt(d.queue.pings, { n: s.ping_count })}`}</span>}
            {terminal && <span>{clock(s.updated_at, d.meta.locale)}</span>}
          </div>
          {s.notes && <p className="mt-1 text-sm">{s.notes}</p>}
        </div>
        <div className="relative flex items-center gap-0.5">
          {s.status === "waiting" && (
            <>
              <Button size="iconSm" variant="ghost" onClick={() => onMove(s, "up")} disabled={busy || index === 0} aria-label={d.queue.moveUp}><ChevronUp className="h-4 w-4" /></Button>
              <Button size="iconSm" variant="ghost" onClick={() => onMove(s, "down")} disabled={busy || isLast} aria-label={d.queue.moveDown}><ChevronDown className="h-4 w-4" /></Button>
            </>
          )}
          <Button size="iconSm" variant="ghost" onClick={() => setMenu((v) => !v)} aria-label={d.queue.more} aria-expanded={menu} disabled={!operational && !terminal}>
            <MoreHorizontal className="h-4 w-4" />
          </Button>
          {menu && (
            <>
              <div className="fixed inset-0 z-10" onClick={() => setMenu(false)} />
              <div role="menu" className="absolute end-0 top-9 z-20 w-52 overflow-hidden rounded-xl border border-border bg-surface py-1 shadow-xl">
                {secondary.map((item) => (
                  <button key={item.id} data-testid={`menu-${item.id}`} role="menuitem" type="button" disabled={busy && item.label !== d.queue.history} onClick={() => { setMenu(false); item.run(); }} className={cn("block w-full px-3 py-2 text-start text-sm hover:bg-surface-2 disabled:opacity-50", item.danger && "text-st-no-show")}>
                    {item.label}
                  </button>
                ))}
              </div>
            </>
          )}
        </div>
      </div>
      {primary.length > 0 && (
        <div className="mt-3 flex gap-2">
          {primary.map((p) => (
            <Button
              key={p.action + p.label}
              variant={p.variant}
              size="lg"
              className="flex-1"
              disabled={busy || (p.action === "ping" && coolingDown)}
              onClick={() => onAct(s, p.action)}
              data-testid={`btn-${p.action}`}
            >
              {p.icon} {p.label}
            </Button>
          ))}
        </div>
      )}
    </article>
  );
}

// ----------------------------------------------------------------------------- dialogs

function EditDialog({ s, onClose, onSaved, maxParty }: { s: QueueSession; onClose: () => void; onSaved: () => void; maxParty: number }) {
  const d = useDict();
  const toast = useToast();
  const [name, setName] = useState(s.customer_name ?? "");
  const [phone, setPhone] = useState(s.customer_phone ?? "");
  const [party, setParty] = useState(s.party_size ? String(s.party_size) : "");
  const [notes, setNotes] = useState(s.notes ?? "");
  const [busy, setBusy] = useState(false);
  return (
    <Dialog open onClose={onClose} title={`${d.queue.edit} · ${s.ticket_code}`}>
      <form
        className="space-y-3"
        onSubmit={async (e) => {
          e.preventDefault();
          setBusy(true);
          try {
            await api(`/api/sessions/${s.id}`, { method: "PATCH", body: { version: s.version, name, phone, partySize: party ? Number(party) : null, notes } });
            onSaved();
          } catch (err) {
            toast(errorText(d.errors, err), "error");
            setBusy(false);
          }
        }}
      >
        <Field label={d.common.name} htmlFor="e-name"><Input id="e-name" value={name} onChange={(e) => setName(e.target.value)} maxLength={80} /></Field>
        <Field label={d.common.phone} htmlFor="e-phone"><Input id="e-phone" value={phone} onChange={(e) => setPhone(e.target.value)} dir="ltr" type="tel" maxLength={20} /></Field>
        <Field label={d.common.partySize} htmlFor="e-party"><Input id="e-party" value={party} onChange={(e) => setParty(e.target.value.replace(/\D/g, ""))} inputMode="numeric" max={maxParty} /></Field>
        <Field label={d.common.notes} htmlFor="e-notes"><Textarea id="e-notes" value={notes} onChange={(e) => setNotes(e.target.value)} maxLength={300} /></Field>
        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="outline" onClick={onClose}>{d.common.cancel}</Button>
          <Button type="submit" disabled={busy}>{busy ? d.common.saving : d.common.save}</Button>
        </div>
      </form>
    </Dialog>
  );
}

interface EventRow { id: number; event_type: string; from_status: QueueStatus | null; to_status: QueueStatus | null; actor_type: string; created_at: string; data: Record<string, unknown> }
interface NotificationRow { id: string; channel: string; status: string; provider: string | null; error: string | null; created_at: string }

function HistoryDialog({ s, onClose }: { s: QueueSession; onClose: () => void }) {
  const d = useDict();
  const [data, setData] = useState<{ events: EventRow[]; notifications: NotificationRow[] } | null>(null);
  useEffect(() => {
    api<{ events: EventRow[]; notifications: NotificationRow[] }>(`/api/sessions/${s.id}/events`).then(setData).catch(() => setData({ events: [], notifications: [] }));
  }, [s.id]);
  const items = data
    ? [
        ...data.events.map((e) => ({ at: e.created_at, text: `${e.event_type}${e.to_status && e.from_status !== e.to_status ? ` → ${d.status[e.to_status]}` : ""}`, who: e.actor_type })),
        ...data.notifications.map((n) => ({ at: n.created_at, text: `${n.channel} · ${n.status}${n.provider ? ` (${n.provider})` : ""}${n.error ? `: ${n.error}` : ""}`, who: "notify" })),
      ].sort((a, b) => a.at.localeCompare(b.at))
    : [];
  return (
    <Dialog open onClose={onClose} title={`${d.queue.history} · ${s.ticket_code}`}>
      {!data ? (
        <p className="text-sm text-muted">{d.common.loading}</p>
      ) : (
        <ol className="space-y-2 text-sm">
          {items.map((i, k) => (
            <li key={k} className="flex gap-3">
              <span className="w-14 shrink-0 text-muted tabular">{clock(i.at, d.meta.locale)}</span>
              <span className="flex-1">{i.text}</span>
              <span className="text-xs text-muted">{i.who}</span>
            </li>
          ))}
        </ol>
      )}
    </Dialog>
  );
}

function RegistrationQr({ url, onClose }: { url: string; onClose: () => void }) {
  const d = useDict();
  const [src, setSrc] = useState<string | null>(null);
  useEffect(() => {
    import("qrcode").then((Q) => Q.toDataURL(`${url}?src=qr`, { margin: 1, width: 400 }).then(setSrc));
  }, [url]);
  return (
    <Dialog open onClose={onClose} title={d.queue.registrationLink}>
      <div className="space-y-3 text-center">
        {/* eslint-disable-next-line @next/next/no-img-element */}
        <div className="mx-auto w-fit rounded-2xl bg-white p-3">{src ? <img src={src} alt="QR" width={260} height={260} /> : <div className="h-[260px] w-[260px]" />}</div>
        <div className="flex items-center gap-2 rounded-xl bg-surface-2 p-2 text-start">
          <Link2 className="h-4 w-4 shrink-0 text-muted" />
          <code className="min-w-0 flex-1 truncate text-xs" dir="ltr">{url}</code>
          <Button size="sm" variant="ghost" onClick={() => navigator.clipboard.writeText(url)}>{d.common.copy}</Button>
        </div>
        <p className="text-xs text-muted"><Ticket className="me-1 inline h-3.5 w-3.5" />{d.branches.qrHint}</p>
      </div>
    </Dialog>
  );
}
