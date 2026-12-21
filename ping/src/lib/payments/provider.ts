import "server-only";

/**
 * Payment provider abstraction. PING ships with the "manual" provider (bank transfer / invoice,
 * recorded by a super admin). Online gateways (e.g. Moyasar, Tap, HyperPay, Stripe) plug in by
 * implementing this interface and handling their webhook in /api/billing/webhook/<provider>,
 * calling the same subscription functions the manual flow uses (see DEPLOYMENT.md → Payments).
 */
export interface CheckoutRequest {
  organizationId: string;
  planCode: string;
  interval: "monthly" | "annual";
  amountMinor: number;
  currency: string;
  successUrl: string;
  cancelUrl: string;
}

export interface PaymentProvider {
  id: string;
  /** Whether the provider can take payments online right now. */
  online: boolean;
  createCheckout?(req: CheckoutRequest): Promise<{ redirectUrl: string }>;
  /** Verifies and parses a webhook; returns a normalized payment event or null to ignore. */
  parseWebhook?(req: Request): Promise<{ organizationId: string; amountMinor: number; currency: string; interval: "monthly" | "annual"; reference: string } | null>;
}

export const manualProvider: PaymentProvider = { id: "manual", online: false };

export function activePaymentProvider(): PaymentProvider {
  // Register online providers here once their credentials are configured.
  return manualProvider;
}
