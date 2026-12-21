import "server-only";
// web-push is CommonJS without a default export when loaded as an external ESM package.
import * as webpush from "web-push";
import { createServiceClient } from "@/lib/supabase/server";
import { AppError } from "@/lib/errors";
import { logError } from "@/lib/log";
import { waitingUrl } from "@/lib/tokens";
import { providerFor, webPushConfigured } from "./registry";
import { DEFAULT_TEMPLATES, renderTemplate } from "./templates";
import type { ExternalChannel, TemplateKey } from "./types";

interface SessionForMessage {
  id: string;
  organization_id: string;
  branch_id: string;
  ticket_code: string;
  customer_phone: string | null;
  guest_nonce: string;
  org_name: string;
  org_locale: "ar" | "en";
  branch_name: string;
}

async function loadSession(sessionId: string): Promise<SessionForMessage> {
  const db = createServiceClient();
  const { data, error } = await db
    .from("queue_sessions")
    .select("id, organization_id, branch_id, ticket_code, customer_phone, guest_nonce, organizations(name, default_locale), branches(name)")
    .eq("id", sessionId)
    .single();
  if (error || !data) throw new AppError("not_found");
  const org = data.organizations as unknown as { name: string; default_locale: "ar" | "en" };
  const branch = data.branches as unknown as { name: string };
  return {
    id: data.id, organization_id: data.organization_id, branch_id: data.branch_id, ticket_code: data.ticket_code,
    customer_phone: data.customer_phone, guest_nonce: data.guest_nonce, org_name: org.name, org_locale: org.default_locale, branch_name: branch.name,
  };
}

async function renderFor(s: SessionForMessage, key: TemplateKey) {
  const db = createServiceClient();
  const { data } = await db
    .from("notification_templates")
    .select("body")
    .eq("organization_id", s.organization_id)
    .eq("template_key", key)
    .eq("locale", s.org_locale)
    .maybeSingle();
  const body = data?.body ?? DEFAULT_TEMPLATES[key][s.org_locale];
  return renderTemplate(body, { business: s.org_name, branch: s.branch_name, ticket: s.ticket_code, link: waitingUrl(s.guest_nonce) });
}

async function log(sessionId: string, channel: string, template: string | null, status: string, provider: string | null, providerId: string | null, error: string | null, actor: string | null) {
  await createServiceClient().rpc("service_log_notification", {
    p_session: sessionId, p_channel: channel, p_template: template, p_status: status, p_provider: provider,
    p_provider_message_id: providerId, p_error: error, p_actor: actor,
  });
}

/**
 * Sends an SMS or WhatsApp message for a session. Callers must have authorized the staff member for
 * the session's branch already (see route handlers). Enforces plan features and monthly limits.
 */
export async function sendExternal(sessionId: string, channel: ExternalChannel, template: TemplateKey, actorUserId: string | null) {
  const db = createServiceClient();
  const s = await loadSession(sessionId);
  if (!s.customer_phone) throw new AppError("phone_required");

  const { data: hasFeature } = await db.rpc("org_has_feature", { p_org: s.organization_id, p_feature: channel });
  if (!hasFeature) throw new AppError("feature_unavailable");

  const { data: usage } = await db.rpc("notification_usage", { p_org: s.organization_id });
  const u = usage as { remaining: number | null } | null;
  if (u && u.remaining !== null && u.remaining <= 0) throw new AppError("plan_limit_notifications");

  const provider = providerFor(channel);
  if (!provider) {
    await log(s.id, channel, template, "skipped", null, null, "channel not configured", actorUserId);
    throw new AppError("channel_unavailable");
  }

  const text = await renderFor(s, template);
  try {
    const res = await provider.send(s.customer_phone, { template, locale: s.org_locale, text });
    await log(s.id, channel, template, res.status, provider.id, res.providerMessageId ?? null, provider.live ? null : "development log only; nothing delivered", actorUserId);
    return { status: res.status, provider: provider.id, live: provider.live };
  } catch (err) {
    const message = err instanceof Error ? err.message : String(err);
    await log(s.id, channel, template, "failed", provider.id, null, message, actorUserId);
    await logError("notifications", `${channel} send failed`, { provider: provider.id, session: s.id, message });
    throw new AppError("channel_unavailable", message);
  }
}

let vapidReady = false;
function ensureVapid() {
  if (vapidReady) return true;
  if (!webPushConfigured()) return false;
  webpush.setVapidDetails(process.env.VAPID_SUBJECT || "mailto:support@example.com", process.env.NEXT_PUBLIC_VAPID_PUBLIC_KEY!, process.env.VAPID_PRIVATE_KEY!);
  vapidReady = true;
  return true;
}

/** Sends a Web Push "your turn" notification to every subscription of the session. */
export async function sendPush(sessionId: string, actorUserId: string | null) {
  if (!ensureVapid()) return { sent: 0 };
  const db = createServiceClient();
  const { data: subs } = await db.from("push_subscriptions").select("id, endpoint, p256dh, auth").eq("session_id", sessionId);
  if (!subs?.length) return { sent: 0 };
  const s = await loadSession(sessionId);
  const text = await renderFor(s, "ping");
  const payload = JSON.stringify({
    title: s.org_locale === "ar" ? "حان دورك!" : "Your turn is ready!",
    body: text,
    url: `/s/${waitingUrl(s.guest_nonce).split("/s/")[1]}`,
    tag: `ping-${s.id}`,
  });
  let sent = 0;
  await Promise.all(
    subs.map(async (sub) => {
      try {
        await webpush.sendNotification({ endpoint: sub.endpoint, keys: { p256dh: sub.p256dh, auth: sub.auth } }, payload, { TTL: 300, urgency: "high" });
        sent++;
        await log(s.id, "web_push", "ping", "sent", "web-push", null, null, actorUserId);
      } catch (err) {
        const status = (err as { statusCode?: number }).statusCode;
        if (status === 404 || status === 410) await db.from("push_subscriptions").delete().eq("id", sub.id);
        await log(s.id, "web_push", "ping", "failed", "web-push", null, `status ${status ?? "?"}`, actorUserId);
      }
    }),
  );
  return { sent };
}

/** Everything that should happen after a successful Ping, beyond the realtime broadcast. */
export async function afterPing(sessionId: string, actorUserId: string) {
  const db = createServiceClient();
  try {
    await log(sessionId, "in_app", "ping", "sent", "realtime", null, null, actorUserId);
    await sendPush(sessionId, actorUserId);
    const { data } = await db.from("queue_sessions").select("customer_phone, branches(auto_sms_on_ping, auto_whatsapp_on_ping)").eq("id", sessionId).single();
    const b = data?.branches as unknown as { auto_sms_on_ping: boolean; auto_whatsapp_on_ping: boolean } | undefined;
    if (data?.customer_phone && b) {
      if (b.auto_whatsapp_on_ping) await sendExternal(sessionId, "whatsapp", "ping", actorUserId).catch(() => undefined);
      if (b.auto_sms_on_ping) await sendExternal(sessionId, "sms", "ping", actorUserId).catch(() => undefined);
    }
  } catch (err) {
    await logError("notifications", "afterPing failed", { session: sessionId, message: err instanceof Error ? err.message : String(err) });
  }
}
