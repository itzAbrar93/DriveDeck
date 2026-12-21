export type ExternalChannel = "sms" | "whatsapp";
export type TemplateKey = "waiting_link" | "ping";

export interface SendContext {
  template: TemplateKey;
  locale: "ar" | "en";
  /** Fully rendered message text. */
  text: string;
}

export interface SendResult {
  providerMessageId?: string;
  /** "sent" for real delivery hand-off; "skipped" for development logging. */
  status: "sent" | "skipped";
}

/**
 * A replaceable external message provider. Implementations live in ./providers and are selected by
 * environment configuration only; the rest of the app never imports a provider directly.
 */
export interface MessageProvider {
  id: string;
  channel: ExternalChannel;
  /** false for development-only providers that never deliver anything. */
  live: boolean;
  send(to: string, ctx: SendContext): Promise<SendResult>;
}
