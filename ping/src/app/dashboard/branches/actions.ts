"use server";

import { revalidatePath } from "next/cache";
import { redirect } from "next/navigation";
import { z } from "zod";
import { createUserClient } from "@/lib/supabase/server";
import { errorCode } from "@/lib/errors";

export type ActionState = { error?: string; ok?: boolean } | null;

export async function createBranch(_: ActionState, form: FormData): Promise<ActionState> {
  const name = String(form.get("name") || "").trim();
  const orgId = String(form.get("orgId") || "");
  if (!name || name.length > 120) return { error: "invalid_input" };
  const supabase = await createUserClient();
  const { data, error } = await supabase.rpc("create_branch", { p_org: orgId, p_name: name });
  if (error) return { error: errorCode(error) };
  redirect(`/dashboard/branches/${data}`);
}

const bool = z.preprocess((v) => v === "on" || v === "true", z.boolean());
const int = (min: number, max: number) => z.coerce.number().int().min(min).max(max);
const time = z.string().regex(/^([01]\d|2[0-3]):[0-5]\d$/);

const branchSchema = z.object({
  name: z.string().trim().min(1).max(120),
  address: z.string().trim().max(300).optional().transform((v) => v || null),
  timezone: z.string().refine((tz) => {
    try {
      new Intl.DateTimeFormat("en", { timeZone: tz });
      return true;
    } catch {
      return false;
    }
  }),
  is_active: bool,
  ticket_prefix: z.string().trim().toUpperCase().regex(/^[A-Z]{0,3}$/),
  self_registration_enabled: bool,
  allow_anonymous: bool,
  require_phone: bool,
  ask_party_size: bool,
  max_party_size: int(1, 500),
  max_queue_size: int(1, 5000),
  eta_mode: z.enum(["fixed", "rolling"]),
  avg_service_minutes: int(1, 240),
  service_points: int(1, 100),
  alert_sound: z.enum(["ping", "chime", "pulse", "bell"]),
  response_timeout_seconds: int(30, 3600),
  timeout_action: z.enum(["none", "postpone", "no_show"]),
  ping_cooldown_seconds: int(5, 300),
  auto_sms_on_ping: bool,
  auto_whatsapp_on_ping: bool,
});

export async function updateBranch(_: ActionState, form: FormData): Promise<ActionState> {
  const id = String(form.get("id") || "");
  const raw = Object.fromEntries(form.entries());
  const parsed = branchSchema.safeParse(raw);
  if (!parsed.success) return { error: "invalid_input" };
  const hours: Record<string, { open: string; close: string; closed: boolean }> = {};
  for (let day = 0; day < 7; day++) {
    const open = String(form.get(`h_open_${day}`) || "09:00");
    const close = String(form.get(`h_close_${day}`) || "22:00");
    if (!time.safeParse(open).success || !time.safeParse(close).success) return { error: "invalid_input" };
    hours[day] = { open, close, closed: form.get(`h_closed_${day}`) === "on" };
  }
  const supabase = await createUserClient();
  const { data, error } = await supabase.from("branches").update({ ...parsed.data, operating_hours: hours }).eq("id", id).select("id");
  if (error) return { error: errorCode(error) };
  if (!data?.length) return { error: "forbidden" };
  revalidatePath(`/dashboard/branches/${id}`);
  return { ok: true };
}

export async function rotateBranchKey(id: string) {
  const supabase = await createUserClient();
  const { error } = await supabase.rpc("rotate_branch_key", { p_branch: id });
  if (error) return { error: errorCode(error) };
  revalidatePath(`/dashboard/branches/${id}`);
  return { ok: true };
}
