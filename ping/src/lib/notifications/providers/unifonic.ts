import type { MessageProvider } from "../types";

/** Unifonic SMS (widely used in Saudi Arabia). https://docs.unifonic.com */
export function unifonicProvider(): MessageProvider | null {
  const appSid = process.env.UNIFONIC_APP_SID;
  const sender = process.env.UNIFONIC_SENDER_ID;
  if (!appSid || !sender) return null;
  return {
    id: "unifonic",
    channel: "sms",
    live: true,
    async send(to, ctx) {
      const body = new URLSearchParams({ AppSid: appSid, SenderID: sender, Recipient: to.replace(/^\+/, ""), Body: ctx.text });
      const res = await fetch("https://el.cloud.unifonic.com/rest/SMS/messages", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body,
        signal: AbortSignal.timeout(10_000),
      });
      const json = (await res.json().catch(() => ({}))) as { success?: boolean | string; message?: string; data?: { MessageID?: string | number } };
      if (!res.ok || String(json.success) !== "true") throw new Error(`unifonic ${res.status}: ${json.message ?? "error"}`);
      return { providerMessageId: json.data?.MessageID ? String(json.data.MessageID) : undefined, status: "sent" };
    },
  };
}
