import type { ExternalChannel, MessageProvider } from "../types";

/**
 * DEVELOPMENT ONLY. Prints messages to the server console instead of sending them.
 * Disabled in production regardless of configuration. Attempts are recorded with status "skipped"
 * and provider "dev-log" so they can never be mistaken for real deliveries.
 */
export function devLogProvider(channel: ExternalChannel): MessageProvider | null {
  if (process.env.NODE_ENV === "production" || process.env.PING_DEV_MESSAGE_LOG !== "true") return null;
  return {
    id: "dev-log",
    channel,
    live: false,
    async send(to, ctx) {
      console.info(`[ping:dev-log] ${channel} to ${to.slice(0, 4)}…${to.slice(-2)} (${ctx.template}/${ctx.locale}): ${ctx.text}`);
      return { status: "skipped" };
    },
  };
}
