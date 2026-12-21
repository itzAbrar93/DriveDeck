"use client";
import Link from "next/link";
import { useActionState, useState } from "react";
import { Download, Printer, RefreshCw } from "lucide-react";
import { updateBranch, rotateBranchKey } from "../actions";
import { useDict } from "@/lib/i18n/client";
import { playSound, unlockAudio, type AlertSound } from "@/lib/sounds";
import type { Branch } from "@/lib/types";
import { Card, CardBody, CardHeader } from "@/components/ui/card";
import { Field, Input, Select } from "@/components/ui/input";
import { Switch } from "@/components/ui/switch";
import { Button, buttonVariants } from "@/components/ui/button";
import { useToast } from "@/components/ui/toast";

const TIMEZONES = ["Asia/Riyadh", "Asia/Dubai", "Asia/Qatar", "Asia/Kuwait", "Asia/Bahrain", "Asia/Muscat", "Africa/Cairo", "Asia/Amman", "Europe/London", "UTC"];

export function BranchSettingsForm({ branch, registrationUrl, qr, features, canDeactivate }: {
  branch: Branch; registrationUrl: string; qr: string; features: Record<string, boolean>; canDeactivate: boolean;
}) {
  const d = useDict();
  const toast = useToast();
  const [state, action, pending] = useActionState(updateBranch, null);
  const [sound, setSound] = useState<AlertSound>(branch.alert_sound);
  const [etaMode, setEtaMode] = useState(branch.eta_mode);
  const hours = branch.operating_hours ?? {};

  return (
    <div className="mx-auto max-w-4xl space-y-6 p-4 lg:p-8">
      <div className="flex items-center justify-between gap-3">
        <h1 className="text-2xl font-extrabold">{branch.name}</h1>
        <Link className={buttonVariants({ variant: "outline", size: "sm" })} href={`/dashboard/queue/${branch.id}`}>{d.nav.queue}</Link>
      </div>

      <Card>
        <CardHeader title={d.branches.qr} description={d.branches.qrHint} />
        <CardBody className="flex flex-col gap-5 sm:flex-row sm:items-center">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img src={qr} alt="QR" width={180} height={180} className="rounded-xl border border-border bg-white p-2" />
          <div className="min-w-0 flex-1 space-y-3">
            <code className="block truncate rounded-lg bg-surface-2 px-3 py-2 text-xs" dir="ltr">{registrationUrl}</code>
            <div className="flex flex-wrap gap-2">
              <a className={buttonVariants({ variant: "outline", size: "sm" })} href={`/api/branches/${branch.id}/qr?format=png`}><Download className="h-4 w-4" />{d.branches.downloadPng}</a>
              <a className={buttonVariants({ variant: "outline", size: "sm" })} href={`/api/branches/${branch.id}/qr?format=svg`}><Download className="h-4 w-4" />{d.branches.downloadSvg}</a>
              <Link className={buttonVariants({ variant: "outline", size: "sm" })} href={`/dashboard/branches/${branch.id}/poster`} target="_blank"><Printer className="h-4 w-4" />{d.branches.printPoster}</Link>
              <Button size="sm" variant="ghost" onClick={async () => {
                if (!confirm(d.branches.rotateKeyConfirm)) return;
                const r = await rotateBranchKey(branch.id);
                toast(r.error ? d.errors.generic : d.common.saved, r.error ? "error" : "success");
              }}><RefreshCw className="h-4 w-4" />{d.branches.rotateKey}</Button>
            </div>
          </div>
        </CardBody>
      </Card>

      <form action={action} className="space-y-6">
        <input type="hidden" name="id" value={branch.id} />
        <Card>
          <CardHeader title={d.branches.general} />
          <CardBody className="grid gap-4 sm:grid-cols-2">
            <Field label={d.common.name} htmlFor="name"><Input id="name" name="name" defaultValue={branch.name} required maxLength={120} /></Field>
            <Field label={d.branches.timezone} htmlFor="timezone">
              <Select id="timezone" name="timezone" defaultValue={branch.timezone}>
                {[...new Set([branch.timezone, ...TIMEZONES])].map((tz) => <option key={tz} value={tz}>{tz}</option>)}
              </Select>
            </Field>
            <div className="sm:col-span-2"><Field label={d.branches.address} htmlFor="address"><Input id="address" name="address" defaultValue={branch.address ?? ""} maxLength={300} /></Field></div>
            <div className="sm:col-span-2">{canDeactivate ? <Switch name="is_active" defaultChecked={branch.is_active} label={d.branches.active} /> : <input type="hidden" name="is_active" value={branch.is_active ? "on" : ""} />}</div>
          </CardBody>
        </Card>

        <Card>
          <CardHeader title={d.branches.registration} />
          <CardBody className="grid gap-4 sm:grid-cols-2">
            <div className="space-y-1 sm:col-span-2">
              <Switch name="self_registration_enabled" defaultChecked={branch.self_registration_enabled} label={d.branches.selfRegistration} />
              <Switch name="allow_anonymous" defaultChecked={branch.allow_anonymous} label={d.branches.allowAnonymous} />
              <Switch name="require_phone" defaultChecked={branch.require_phone} label={d.branches.requirePhone} />
              <Switch name="ask_party_size" defaultChecked={branch.ask_party_size} label={d.branches.askPartySize} />
            </div>
            <Field label={d.branches.ticketPrefix} hint={d.branches.ticketPrefixHint} htmlFor="ticket_prefix"><Input id="ticket_prefix" name="ticket_prefix" defaultValue={branch.ticket_prefix} maxLength={3} pattern="[A-Za-z]{0,3}" dir="ltr" /></Field>
            <Field label={d.branches.maxPartySize} htmlFor="max_party_size"><Input id="max_party_size" name="max_party_size" type="number" min={1} max={500} defaultValue={branch.max_party_size} /></Field>
            <Field label={d.branches.maxQueue} htmlFor="max_queue_size"><Input id="max_queue_size" name="max_queue_size" type="number" min={1} max={5000} defaultValue={branch.max_queue_size} /></Field>
          </CardBody>
        </Card>

        <Card>
          <CardHeader title={d.branches.eta} />
          <CardBody className="grid gap-4 sm:grid-cols-3">
            <Field label={d.branches.etaMode} htmlFor="eta_mode">
              <Select id="eta_mode" name="eta_mode" value={etaMode} onChange={(e) => setEtaMode(e.target.value as "fixed" | "rolling")}>
                <option value="rolling">{d.branches.etaRolling}</option>
                <option value="fixed">{d.branches.etaFixed}</option>
              </Select>
            </Field>
            <Field label={d.branches.avgMinutes} htmlFor="avg_service_minutes"><Input id="avg_service_minutes" name="avg_service_minutes" type="number" min={1} max={240} defaultValue={branch.avg_service_minutes} /></Field>
            <Field label={d.branches.servicePoints} htmlFor="service_points"><Input id="service_points" name="service_points" type="number" min={1} max={100} defaultValue={branch.service_points} /></Field>
          </CardBody>
        </Card>

        <Card>
          <CardHeader title={d.branches.notifications} />
          <CardBody className="grid gap-4 sm:grid-cols-2">
            <Field label={d.branches.alertSound} htmlFor="alert_sound">
              <div className="flex gap-2">
                <Select id="alert_sound" name="alert_sound" value={sound} onChange={(e) => setSound(e.target.value as AlertSound)}>
                  {(["ping", "chime", "pulse", "bell"] as const).map((s) => <option key={s} value={s}>{d.branches.sounds[s]}</option>)}
                </Select>
                <Button type="button" variant="outline" onClick={async () => { await unlockAudio(); playSound(sound); }}>▶</Button>
              </div>
            </Field>
            <Field label={d.branches.cooldown} htmlFor="ping_cooldown_seconds"><Input id="ping_cooldown_seconds" name="ping_cooldown_seconds" type="number" min={5} max={300} defaultValue={branch.ping_cooldown_seconds} /></Field>
            <Field label={d.branches.responseTimeout} htmlFor="response_timeout_seconds"><Input id="response_timeout_seconds" name="response_timeout_seconds" type="number" min={30} max={3600} defaultValue={branch.response_timeout_seconds} /></Field>
            <Field label={d.branches.timeoutAction} htmlFor="timeout_action">
              <Select id="timeout_action" name="timeout_action" defaultValue={branch.timeout_action}>
                <option value="none">{d.branches.timeoutNone}</option>
                <option value="postpone">{d.branches.timeoutPostpone}</option>
                <option value="no_show">{d.branches.timeoutNoShow}</option>
              </Select>
            </Field>
            <div className="sm:col-span-2">
              <Switch name="auto_sms_on_ping" defaultChecked={branch.auto_sms_on_ping} label={d.branches.autoSms} disabled={!features.sms} />
              <Switch name="auto_whatsapp_on_ping" defaultChecked={branch.auto_whatsapp_on_ping} label={d.branches.autoWhatsapp} disabled={!features.whatsapp} />
            </div>
          </CardBody>
        </Card>

        <Card>
          <CardHeader title={d.branches.hours} />
          <CardBody className="space-y-2">
            {d.branches.days.map((day, i) => {
              const h = hours[i] ?? { open: "09:00", close: "23:00", closed: false };
              return (
                <div key={i} className="grid grid-cols-[7rem_1fr_1fr_auto] items-center gap-2">
                  <span className="text-sm font-medium">{day}</span>
                  <Input name={`h_open_${i}`} type="time" defaultValue={h.open} aria-label={`${day} ${d.common.from}`} />
                  <Input name={`h_close_${i}`} type="time" defaultValue={h.close} aria-label={`${day} ${d.common.to}`} />
                  <label className="flex items-center gap-2 text-sm"><input type="checkbox" name={`h_closed_${i}`} defaultChecked={!!h.closed} className="h-4 w-4 accent-[var(--signal)]" />{d.branches.closed}</label>
                </div>
              );
            })}
          </CardBody>
        </Card>

        <div className="sticky bottom-4 flex items-center justify-end gap-3 rounded-2xl border border-border bg-surface/95 p-3 backdrop-blur">
          {state?.error && <span role="alert" className="text-sm text-st-no-show">{(d.errors as Record<string, string>)[state.error] ?? d.errors.generic}</span>}
          {state?.ok && <span role="status" className="text-sm text-st-arrived">{d.common.saved}</span>}
          <Button type="submit" size="lg" disabled={pending}>{pending ? d.common.saving : d.common.save}</Button>
        </div>
      </form>
    </div>
  );
}
