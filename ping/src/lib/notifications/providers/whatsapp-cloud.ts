import type { MessageProvider } from "../types";

/**
 * WhatsApp Business Cloud API (Meta). Business-initiated messages must use pre-approved templates;
 * each template is expected to have a single body parameter {{1}} that receives the rendered text.
 * https://developers.facebook.com/docs/whatsapp/cloud-api/guides/send-message-templates
 */
export function whatsappCloudProvider(): MessageProvider | null {
  const token = process.env.WHATSAPP_ACCESS_TOKEN;
  const phoneId = process.env.WHATSAPP_PHONE_NUMBER_ID;
  if (!token || !phoneId) return null;
  return {
    id: "whatsapp-cloud",
    channel: "whatsapp",
    live: true,
    async send(to, ctx) {
      const name = ctx.template === "ping" ? process.env.WHATSAPP_TEMPLATE_PING || "ping_your_turn" : process.env.WHATSAPP_TEMPLATE_LINK || "ping_waiting_link";
      const lang = ctx.locale === "ar" ? process.env.WHATSAPP_TEMPLATE_LANG_AR || "ar" : process.env.WHATSAPP_TEMPLATE_LANG_EN || "en";
      const res = await fetch(`https://graph.facebook.com/v21.0/${encodeURIComponent(phoneId)}/messages`, {
        method: "POST",
        headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" },
        body: JSON.stringify({
          messaging_product: "whatsapp",
          to: to.replace(/^\+/, ""),
          type: "template",
          template: { name, language: { code: lang }, components: [{ type: "body", parameters: [{ type: "text", text: ctx.text.slice(0, 1000) }] }] },
        }),
        signal: AbortSignal.timeout(10_000),
      });
      const json = (await res.json().catch(() => ({}))) as { messages?: { id: string }[]; error?: { message?: string } };
      if (!res.ok) throw new Error(`whatsapp ${res.status}: ${json.error?.message ?? "error"}`);
      return { providerMessageId: json.messages?.[0]?.id, status: "sent" };
    },
  };
}
