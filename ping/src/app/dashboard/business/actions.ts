"use server";

import { randomBytes } from "node:crypto";
import { revalidatePath } from "next/cache";
import { z } from "zod";
import { createServiceClient, createUserClient } from "@/lib/supabase/server";
import { errorCode } from "@/lib/errors";
import { getStaffContext } from "@/lib/auth";
import { normalizePhone } from "@/lib/phone";

export type BizState = { error?: string; ok?: boolean } | null;

async function owner() {
  const ctx = await getStaffContext();
  if (!ctx || ctx.role !== "owner") return null;
  return ctx;
}

const profileSchema = z.object({
  name: z.string().trim().min(2).max(120),
  contact_email: z.union([z.email().max(200), z.literal("")]).transform((v) => v || null),
  contact_phone: z.string().max(32).transform((v) => (v ? normalizePhone(v) ?? "invalid" : null)).refine((v) => v !== "invalid"),
  default_locale: z.enum(["ar", "en"]),
  data_retention_days: z.coerce.number().int().min(1).max(3650),
  brand_color: z.union([z.string().regex(/^#[0-9a-fA-F]{6}$/), z.literal("")]).transform((v) => v || null),
});

export async function updateProfile(_: BizState, form: FormData): Promise<BizState> {
  const ctx = await owner();
  if (!ctx) return { error: "forbidden" };
  const parsed = profileSchema.safeParse(Object.fromEntries(form.entries()));
  if (!parsed.success) return { error: "invalid_input" };
  const update: Record<string, unknown> = { ...parsed.data };
  if (!ctx.subscription.plan.features?.custom_branding) delete update.brand_color;
  const supabase = await createUserClient();
  const { error } = await supabase.from("organizations").update(update).eq("id", ctx.org.id);
  if (error) return { error: errorCode(error) };
  revalidatePath("/dashboard", "layout");
  return { ok: true };
}

const MAX_LOGO = 512 * 1024;
const TYPES: Record<string, string> = { "image/png": "png", "image/jpeg": "jpg", "image/webp": "webp" };

function sniff(buf: Buffer): string | null {
  if (buf.subarray(0, 8).equals(Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]))) return "image/png";
  if (buf[0] === 0xff && buf[1] === 0xd8 && buf[2] === 0xff) return "image/jpeg";
  if (buf.subarray(0, 4).toString() === "RIFF" && buf.subarray(8, 12).toString() === "WEBP") return "image/webp";
  return null;
}

export async function uploadLogo(_: BizState, form: FormData): Promise<BizState> {
  const ctx = await owner();
  if (!ctx) return { error: "forbidden" };
  if (!ctx.subscription.plan.features?.custom_branding) return { error: "feature_unavailable" };
  const file = form.get("logo");
  if (!(file instanceof File) || file.size === 0 || file.size > MAX_LOGO) return { error: "invalid_input" };
  const buf = Buffer.from(await file.arrayBuffer());
  const type = sniff(buf); // trust the bytes, not the declared type
  if (!type) return { error: "invalid_input" };
  const path = `${ctx.org.id}/${randomBytes(8).toString("hex")}.${TYPES[type]}`;
  const admin = createServiceClient();
  const { error } = await admin.storage.from("logos").upload(path, buf, { contentType: type, upsert: false, cacheControl: "31536000" });
  if (error) return { error: "invalid_input" };
  const url = admin.storage.from("logos").getPublicUrl(path).data.publicUrl;
  const supabase = await createUserClient();
  const { error: e2 } = await supabase.from("organizations").update({ logo_url: url }).eq("id", ctx.org.id);
  if (e2) return { error: errorCode(e2) };
  revalidatePath("/dashboard", "layout");
  return { ok: true };
}

export async function removeLogo(): Promise<BizState> {
  const ctx = await owner();
  if (!ctx) return { error: "forbidden" };
  const supabase = await createUserClient();
  await supabase.from("organizations").update({ logo_url: null }).eq("id", ctx.org.id);
  revalidatePath("/dashboard", "layout");
  return { ok: true };
}

export async function saveTemplates(_: BizState, form: FormData): Promise<BizState> {
  const ctx = await owner();
  if (!ctx) return { error: "forbidden" };
  const supabase = await createUserClient();
  for (const key of ["waiting_link", "ping"] as const) {
    for (const locale of ["ar", "en"] as const) {
      const body = String(form.get(`${key}_${locale}`) || "").trim().slice(0, 600);
      if (body) {
        const { error } = await supabase.from("notification_templates").upsert({ organization_id: ctx.org.id, template_key: key, locale, body }, { onConflict: "organization_id,template_key,locale" });
        if (error) return { error: errorCode(error) };
      } else {
        await supabase.from("notification_templates").delete().eq("organization_id", ctx.org.id).eq("template_key", key).eq("locale", locale);
      }
    }
  }
  revalidatePath("/dashboard/business");
  return { ok: true };
}
