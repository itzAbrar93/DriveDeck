import "server-only";
import type { ExternalChannel, MessageProvider } from "./types";
import { twilioProvider } from "./providers/twilio";
import { unifonicProvider } from "./providers/unifonic";
import { whatsappCloudProvider } from "./providers/whatsapp-cloud";
import { devLogProvider } from "./providers/dev-log";

/** Picks the provider for a channel from environment configuration. Add new providers here. */
export function providerFor(channel: ExternalChannel): MessageProvider | null {
  if (channel === "sms") return unifonicProvider() ?? twilioProvider() ?? devLogProvider("sms");
  return whatsappCloudProvider() ?? devLogProvider("whatsapp");
}

export function webPushConfigured() {
  return !!(process.env.NEXT_PUBLIC_VAPID_PUBLIC_KEY && process.env.VAPID_PRIVATE_KEY);
}

export function providerStatus() {
  const sms = providerFor("sms");
  const wa = providerFor("whatsapp");
  return {
    sms: sms ? { provider: sms.id, live: sms.live } : null,
    whatsapp: wa ? { provider: wa.id, live: wa.live } : null,
    webPush: webPushConfigured(),
  };
}
