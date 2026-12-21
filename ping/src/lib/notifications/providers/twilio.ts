import type { MessageProvider } from "../types";

/** Twilio Programmable Messaging (SMS). https://www.twilio.com/docs/messaging/api/message-resource */
export function twilioProvider(): MessageProvider | null {
  const sid = process.env.TWILIO_ACCOUNT_SID;
  const token = process.env.TWILIO_AUTH_TOKEN;
  const from = process.env.TWILIO_FROM;
  const service = process.env.TWILIO_MESSAGING_SERVICE_SID;
  if (!sid || !token || (!from && !service)) return null;
  return {
    id: "twilio",
    channel: "sms",
    live: true,
    async send(to, ctx) {
      const body = new URLSearchParams({ To: to, Body: ctx.text });
      if (service) body.set("MessagingServiceSid", service);
      else body.set("From", from!);
      const res = await fetch(`https://api.twilio.com/2010-04-01/Accounts/${encodeURIComponent(sid)}/Messages.json`, {
        method: "POST",
        headers: {
          Authorization: "Basic " + Buffer.from(`${sid}:${token}`).toString("base64"),
          "Content-Type": "application/x-www-form-urlencoded",
        },
        body,
        signal: AbortSignal.timeout(10_000),
      });
      const json = (await res.json().catch(() => ({}))) as { sid?: string; message?: string };
      if (!res.ok) throw new Error(`twilio ${res.status}: ${json.message ?? "error"}`);
      return { providerMessageId: json.sid, status: "sent" };
    },
  };
}
