"use client";
import { useEffect, useState } from "react";
import QRCode from "qrcode";
import { Copy, ExternalLink, MessageCircle, MessageSquareText, Send } from "lucide-react";
import { useDict } from "@/lib/i18n/client";
import { fmt } from "@/lib/i18n/config";
import { waDigits } from "@/lib/phone";
import { Dialog } from "@/components/ui/dialog";
import { Button } from "@/components/ui/button";
import { useToast } from "@/components/ui/toast";
import { api, errorText } from "./api";

export interface ShareTarget {
  id: string;
  ticket_code: string;
  url: string;
  phone: string | null;
}

export function ShareDialog({ target, onClose, message, channels }: {
  target: ShareTarget | null;
  onClose: () => void;
  message: (t: ShareTarget) => string;
  channels: { sms: boolean; whatsapp: boolean; smsLive: boolean; whatsappLive: boolean };
}) {
  const d = useDict();
  const toast = useToast();
  const [qr, setQr] = useState<string | null>(null);
  const [sending, setSending] = useState<string | null>(null);

  useEffect(() => {
    if (!target) return;
    QRCode.toDataURL(target.url, { margin: 1, width: 360, errorCorrectionLevel: "M", color: { dark: "#0E1116", light: "#FFFFFF" } }).then(setQr);
    return () => setQr(null);
  }, [target]);

  if (!target) return null;
  const text = message(target);

  async function send(channel: "sms" | "whatsapp") {
    setSending(channel);
    try {
      const r = await api<{ status: string; live: boolean }>(`/api/sessions/${target!.id}/send`, { body: { channel, template: "waiting_link" } });
      toast(r.live ? d.queue.sent : `${d.queue.sent} (${d.common.devOnly})`, "success");
    } catch (e) {
      toast(errorText(d.errors, e), "error");
    } finally {
      setSending(null);
    }
  }

  return (
    <Dialog open onClose={onClose} title={fmt(d.queue.ticketCreated, { code: target.ticket_code })}>
      <div className="space-y-4">
        <p className="text-sm text-muted">{d.queue.shareHint}</p>
        <div className="mx-auto w-fit rounded-2xl border border-border bg-white p-3">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          {qr ? <img src={qr} alt="QR" width={220} height={220} data-testid="share-qr" /> : <div className="h-[220px] w-[220px]" />}
        </div>
        <div className="flex items-center gap-2 rounded-xl bg-surface-2 p-2">
          <code className="min-w-0 flex-1 truncate text-xs" dir="ltr" data-testid="share-url">{target.url}</code>
          <a href={target.url} target="_blank" rel="noreferrer noopener" className="rounded-lg p-1.5 hover:bg-border" aria-label={d.queue.openLink}><ExternalLink className="h-4 w-4" /></a>
        </div>
        <div className="grid grid-cols-3 gap-2">
          <Button variant="ink" onClick={async () => { await navigator.clipboard.writeText(target.url); toast(d.common.copied, "success"); }}>
            <Copy className="h-4 w-4" /> {d.common.copy}
          </Button>
          <a className="inline-flex h-10 items-center justify-center gap-2 rounded-xl bg-[#1f9d55] px-3 text-sm font-semibold text-white" target="_blank" rel="noreferrer noopener"
            href={`https://wa.me/${target.phone ? waDigits(target.phone) : ""}?text=${encodeURIComponent(text)}`}>
            <MessageCircle className="h-4 w-4" /> {d.queue.whatsapp}
          </a>
          <a className="inline-flex h-10 items-center justify-center gap-2 rounded-xl border border-border px-3 text-sm font-semibold" href={`sms:${target.phone ?? ""}?&body=${encodeURIComponent(text)}`}>
            <MessageSquareText className="h-4 w-4" /> {d.queue.sms}
          </a>
        </div>
        {target.phone && (channels.sms || channels.whatsapp) && (
          <div className="flex flex-wrap gap-2 border-t border-border pt-3">
            {channels.sms && (
              <Button size="sm" variant="outline" onClick={() => send("sms")} disabled={!!sending}>
                <Send className="h-4 w-4" /> {d.queue.sendSms}{!channels.smsLive && ` · ${d.common.devOnly}`}
              </Button>
            )}
            {channels.whatsapp && (
              <Button size="sm" variant="outline" onClick={() => send("whatsapp")} disabled={!!sending}>
                <Send className="h-4 w-4" /> {d.queue.sendWhatsapp}{!channels.whatsappLive && ` · ${d.common.devOnly}`}
              </Button>
            )}
          </div>
        )}
      </div>
    </Dialog>
  );
}
