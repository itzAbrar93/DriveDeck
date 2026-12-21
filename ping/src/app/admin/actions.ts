"use server";

import { revalidatePath } from "next/cache";
import { redirect } from "next/navigation";
import { z } from "zod";
import { createServiceClient, createUserClient } from "@/lib/supabase/server";
import { errorCode } from "@/lib/errors";
import { isPlatformAdmin } from "@/lib/auth";
import { slugSchema } from "@/lib/validation";

export type AdminState = { error?: string; ok?: boolean } | null;

async function guard() {
  if (!(await isPlatformAdmin())) throw new Error("forbidden");
  return createUserClient();
}

export async function setOrgStatus(orgId: string, status: "active" | "suspended", reason: string): Promise<AdminState> {
  const supabase = await guard();
  const { error } = await supabase.rpc("admin_set_org_status", { p_org: orgId, p_status: status, p_reason: reason || null });
  if (error) return { error: errorCode(error) };
  revalidatePath(`/admin/organizations/${orgId}`);
  return { ok: true };
}

const optDate = z.string().optional().transform((v) => (v ? new Date(v).toISOString() : null));

export async function updateSubscription(_: AdminState, form: FormData): Promise<AdminState> {
  const supabase = await guard();
  const parsed = z.object({
    orgId: z.uuid(),
    plan: z.string().min(1),
    status: z.enum(["trialing", "active", "past_due", "canceled", "expired"]),
    interval: z.enum(["monthly", "annual"]),
    trialEnds: optDate,
    periodEnd: optDate,
    graceEnds: optDate,
  }).safeParse(Object.fromEntries(form.entries()));
  if (!parsed.success) return { error: "invalid_input" };
  const v = parsed.data;
  const { error } = await supabase.rpc("admin_update_subscription", {
    p_org: v.orgId, p_plan_code: v.plan, p_status: v.status, p_interval: v.interval,
    p_trial_ends_at: v.trialEnds, p_period_end: v.periodEnd, p_grace_ends_at: v.graceEnds,
  });
  if (error) return { error: errorCode(error) };
  revalidatePath(`/admin/organizations/${v.orgId}`);
  return { ok: true };
}

export async function recordPayment(_: AdminState, form: FormData): Promise<AdminState> {
  const supabase = await guard();
  const parsed = z.object({
    orgId: z.uuid(),
    amount: z.coerce.number().int().min(0),
    currency: z.string().length(3),
    interval: z.enum(["monthly", "annual"]),
    reference: z.string().max(120).optional(),
    note: z.string().max(300).optional(),
  }).safeParse(Object.fromEntries(form.entries()));
  if (!parsed.success) return { error: "invalid_input" };
  const v = parsed.data;
  const { error } = await supabase.rpc("admin_record_payment", { p_org: v.orgId, p_amount_minor: v.amount, p_currency: v.currency, p_interval: v.interval, p_reference: v.reference ?? null, p_note: v.note ?? null });
  if (error) return { error: errorCode(error) };
  revalidatePath(`/admin/organizations/${v.orgId}`);
  return { ok: true };
}

export async function createOrg(_: AdminState, form: FormData): Promise<AdminState> {
  const supabase = await guard();
  const parsed = z.object({
    name: z.string().trim().min(2).max(120),
    slug: slugSchema,
    email: z.email(),
    password: z.string().min(8).optional().or(z.literal("")),
    plan: z.string().min(1),
    locale: z.enum(["ar", "en"]),
  }).safeParse(Object.fromEntries(form.entries()));
  if (!parsed.success) return { error: "invalid_input" };
  const v = parsed.data;
  const admin = createServiceClient();
  const { data: existing } = await admin.rpc("service_find_user_by_email", { p_email: v.email });
  let owner = existing as string | null;
  if (!owner) {
    if (!v.password) return { error: "weak_password" };
    const { data, error } = await admin.auth.admin.createUser({ email: v.email, password: v.password, email_confirm: true, user_metadata: { locale: v.locale } });
    if (error || !data.user) return { error: "invalid_input" };
    owner = data.user.id;
  }
  const { data: orgId, error } = await supabase.rpc("admin_create_organization", { p_owner: owner, p_name: v.name, p_slug: v.slug, p_plan_code: v.plan, p_locale: v.locale });
  if (error) return { error: errorCode(error) };
  redirect(`/admin/organizations/${orgId}`);
}

export async function upsertPlan(_: AdminState, form: FormData): Promise<AdminState> {
  const supabase = await guard();
  const num = (k: string) => {
    const v = String(form.get(k) ?? "").trim();
    return v === "" ? null : Number(v);
  };
  const features: Record<string, boolean> = {};
  for (const f of ["analytics", "csv_export", "sms", "whatsapp", "custom_branding", "web_push"]) features[f] = form.get(`f_${f}`) === "on";
  const plan = {
    code: String(form.get("code") || "").trim(),
    name_en: String(form.get("name_en") || "").trim(),
    name_ar: String(form.get("name_ar") || "").trim(),
    price_monthly_minor: num("price_monthly_minor"),
    price_annual_minor: num("price_annual_minor"),
    currency: String(form.get("currency") || "SAR").toUpperCase(),
    trial_days: num("trial_days") ?? 14,
    max_branches: num("max_branches") ?? 1,
    max_staff: num("max_staff") ?? 3,
    monthly_notification_limit: num("monthly_notification_limit"),
    features,
    is_active: form.get("is_active") === "on",
    is_public: form.get("is_public") === "on",
    sort_order: num("sort_order") ?? 0,
  };
  if (!/^[a-z0-9_-]{2,40}$/.test(plan.code) || !plan.name_en || !plan.name_ar || Object.values(plan).some((x) => typeof x === "number" && (Number.isNaN(x) || x < 0))) return { error: "invalid_input" };
  const { error } = await supabase.rpc("admin_upsert_plan", { p_plan: plan });
  if (error) return { error: errorCode(error) };
  revalidatePath("/admin/plans");
  return { ok: true };
}

export async function saveSettings(_: AdminState, form: FormData): Promise<AdminState> {
  const supabase = await guard();
  const entries: [string, unknown][] = [
    ["default_plan_code", String(form.get("default_plan_code") || "trial")],
    ["grace_period_days", Math.max(0, Math.min(90, Number(form.get("grace_period_days")) || 0))],
    ["self_signup_enabled", form.get("self_signup_enabled") === "on"],
    ["maintenance_banner", String(form.get("maintenance_banner") || "").slice(0, 300)],
    ["public_registration_rate_per_minute", Math.max(1, Math.min(1000, Number(form.get("public_registration_rate_per_minute")) || 20))],
  ];
  for (const [k, v] of entries) {
    const { error } = await supabase.rpc("admin_set_setting", { p_key: k, p_value: v });
    if (error) return { error: errorCode(error) };
  }
  revalidatePath("/admin/settings");
  return { ok: true };
}
