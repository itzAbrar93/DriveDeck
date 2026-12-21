export type QueueStatus = "waiting" | "notified" | "acknowledged" | "arrived" | "completed" | "postponed" | "no_show" | "cancelled";
export type OrgRole = "owner" | "manager" | "receptionist";
export type SubscriptionState = "trialing" | "active" | "past_due" | "grace" | "expired" | "suspended";

export interface Branch {
  id: string;
  organization_id: string;
  name: string;
  public_key: string;
  address: string | null;
  timezone: string;
  is_active: boolean;
  accepting_customers: boolean;
  operating_hours: Record<string, { open: string; close: string; closed?: boolean }>;
  ticket_prefix: string;
  self_registration_enabled: boolean;
  allow_anonymous: boolean;
  require_phone: boolean;
  ask_party_size: boolean;
  max_party_size: number;
  max_queue_size: number;
  eta_mode: "fixed" | "rolling";
  avg_service_minutes: number;
  service_points: number;
  alert_sound: "ping" | "chime" | "pulse" | "bell";
  response_timeout_seconds: number;
  timeout_action: "none" | "postpone" | "no_show";
  ping_cooldown_seconds: number;
  auto_sms_on_ping: boolean;
  auto_whatsapp_on_ping: boolean;
}

export interface Organization {
  id: string;
  name: string;
  slug: string;
  logo_url: string | null;
  brand_color: string | null;
  default_locale: "ar" | "en";
  contact_email: string | null;
  contact_phone: string | null;
  status: "active" | "suspended";
  data_retention_days: number;
}

export interface QueueSession {
  id: string;
  organization_id: string;
  branch_id: string;
  service_date: string;
  ticket_number: number;
  ticket_code: string;
  customer_name: string | null;
  customer_phone: string | null;
  party_size: number | null;
  notes: string | null;
  source: "staff" | "qr" | "link";
  status: QueueStatus;
  sort_key: number;
  version: number;
  ping_count: number;
  last_pinged_at: string | null;
  customer_response: "coming" | "more_time" | null;
  responded_at: string | null;
  created_at: string;
  notified_at: string | null;
  acknowledged_at: string | null;
  arrived_at: string | null;
  completed_at: string | null;
  postponed_at: string | null;
  no_show_at: string | null;
  cancelled_at: string | null;
  updated_at: string;
  pii_purged_at: string | null;
}

export interface Plan {
  id: string;
  code: string;
  name_en: string;
  name_ar: string;
  description_en: string | null;
  description_ar: string | null;
  price_monthly_minor: number | null;
  price_annual_minor: number | null;
  currency: string;
  trial_days: number;
  max_branches: number;
  max_staff: number;
  monthly_notification_limit: number | null;
  features: Record<string, boolean>;
  is_active: boolean;
  is_public: boolean;
  sort_order: number;
}

/** Columns staff dashboards read. guest_nonce is intentionally excluded from client payloads. */
export const SESSION_COLUMNS =
  "id,organization_id,branch_id,service_date,ticket_number,ticket_code,customer_name,customer_phone,party_size,notes,source,status,sort_key,version,ping_count,last_pinged_at,customer_response,responded_at,created_at,notified_at,acknowledged_at,arrived_at,completed_at,postponed_at,no_show_at,cancelled_at,updated_at,pii_purged_at";
