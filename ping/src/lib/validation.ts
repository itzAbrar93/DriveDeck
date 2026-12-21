import { z } from "zod";
import { normalizePhone } from "@/lib/phone";

const cleanText = (max: number) =>
  z
    .string()
    .max(max * 4)
    .transform((s) => s.replace(/[\u0000-\u001F\u007F<>]/g, "").trim().slice(0, max))
    .optional()
    .nullable()
    .transform((s) => (s ? s : null));

export const phoneField = z
  .string()
  .max(32)
  .optional()
  .nullable()
  .transform((v, ctx) => {
    const p = normalizePhone(v);
    if (p === undefined) {
      ctx.addIssue({ code: "custom", message: "invalid_phone" });
      return z.NEVER;
    }
    return p;
  });

// Always null when absent: an undefined value is dropped from the RPC body and PostgREST would then
// fail to match the function signature.
export const partyField = z.coerce.number().int().min(1).max(500).optional().nullable().catch(null).transform((v) => v ?? null);

export const createSessionSchema = z.object({
  branchId: z.uuid(),
  name: cleanText(80),
  phone: phoneField,
  partySize: partyField,
  notes: cleanText(300),
});

export const publicRegisterSchema = z.object({
  branchKey: z.string().regex(/^[a-f0-9]{12,32}$/),
  name: cleanText(80),
  phone: phoneField,
  partySize: partyField,
  consent: z.boolean().optional().default(false),
  source: z.enum(["qr", "link"]).default("link"),
  // Honeypot: real users never fill this hidden field.
  website: z.string().max(200).optional(),
});

export const actionSchema = z.object({
  action: z.enum(["ping", "arrive", "complete", "no_show", "postpone", "requeue", "cancel"]),
  version: z.number().int().positive(),
});

export const editSessionSchema = z.object({
  version: z.number().int().positive(),
  name: cleanText(80),
  phone: phoneField,
  partySize: partyField,
  notes: cleanText(300),
});

export const moveSchema = z.object({
  direction: z.enum(["up", "down", "top", "bottom"]),
  version: z.number().int().positive(),
});

export const guestRespondSchema = z.object({
  action: z.enum(["coming", "more_time", "cancel"]),
});

export const pushSubscriptionSchema = z.object({
  endpoint: z.url().startsWith("https://").max(1000),
  keys: z.object({ p256dh: z.string().min(10).max(200), auth: z.string().min(8).max(100) }),
});

export const slugSchema = z
  .string()
  .trim()
  .toLowerCase()
  .regex(/^[a-z0-9](?:[a-z0-9-]{1,46}[a-z0-9])$/);

export { cleanText };
