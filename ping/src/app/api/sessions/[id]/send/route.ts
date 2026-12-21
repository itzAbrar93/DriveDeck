import { z } from "zod";
import { staffHandler, parseJson, isUuid, type IdParams } from "@/lib/api";
import { AppError } from "@/lib/errors";
import { rateLimit } from "@/lib/rate-limit";
import { sendExternal } from "@/lib/notifications/service";

const schema = z.object({ channel: z.enum(["sms", "whatsapp"]), template: z.enum(["waiting_link", "ping"]) });

export const POST = staffHandler<IdParams>(async ({ req, supabase, userId, ctx }) => {
  const { id } = await ctx.params;
  if (!isUuid(id)) throw new AppError("not_found");
  const input = await parseJson(req, schema);
  // Authorization: the session must be visible to this staff member under RLS.
  const { data } = await supabase.from("queue_sessions").select("id").eq("id", id).maybeSingle();
  if (!data) throw new AppError("not_found");
  await rateLimit(`send:${id}`, 5, 600);
  return sendExternal(id, input.channel, input.template, userId);
}, { limit: 60 });
